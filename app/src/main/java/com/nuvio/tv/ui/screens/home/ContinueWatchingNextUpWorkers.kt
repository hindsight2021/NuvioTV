package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.domain.model.WatchProgress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Orders Continue Watching "next up" seed candidates into lookup priority tiers while
 * preserving the original relative ordering within each tier.
 *
 * Tier 1: seeds whose [WatchProgress.contentId] is in [advancedSeedContentIds] (e.g. a show the
 *         user just finished an episode of, whose cached CW card was invalidated and must be
 *         resolved first).
 * Tier 2: remaining seeds that are already cached ([isCached] returns true) — zero network lookups.
 * Tier 3: remaining uncached seeds, capped so the total number of uncached seeds
 *         (Tier 1 uncached + Tier 3) does not exceed [maxUncachedLookups].
 *
 * The result is deduplicated by [WatchProgress.contentId], keeping the first occurrence in
 * priority order.
 */
internal fun orderNextUpSeedsForLookup(
    seedsCandidates: List<WatchProgress>,
    advancedSeedContentIds: Set<String>,
    maxUncachedLookups: Int,
    isCached: (WatchProgress) -> Boolean
): List<WatchProgress> {
    if (seedsCandidates.isEmpty()) return emptyList()

    val cap = maxUncachedLookups.coerceAtLeast(0)

    val seenContentIds = HashSet<String>(seedsCandidates.size)
    val uniqueSeeds = ArrayList<WatchProgress>(seedsCandidates.size)
    for (seed in seedsCandidates) {
        if (seenContentIds.add(seed.contentId)) {
            uniqueSeeds.add(seed)
        }
    }

    val tier1 = ArrayList<WatchProgress>()
    val tier2 = ArrayList<WatchProgress>()
    val tier3Candidates = ArrayList<WatchProgress>()

    for (seed in uniqueSeeds) {
        when {
            seed.contentId in advancedSeedContentIds -> tier1.add(seed)
            isCached(seed) -> tier2.add(seed)
            else -> tier3Candidates.add(seed)
        }
    }

    val tier1UncachedCount = tier1.count { !isCached(it) }
    val remainingUncachedBudget = (cap - tier1UncachedCount).coerceAtLeast(0)
    val tier3 = if (tier3Candidates.size <= remainingUncachedBudget) {
        tier3Candidates
    } else {
        tier3Candidates.subList(0, remainingUncachedBudget)
    }

    val result = ArrayList<WatchProgress>(tier1.size + tier2.size + tier3.size)
    result.addAll(tier1)
    result.addAll(tier2)
    result.addAll(tier3)
    return result
}

/**
 * Runs [processSeed] over [seeds] using a fixed pool of worker coroutines that pull indices from
 * an [AtomicInteger], guaranteeing that seeds start strictly in priority order
 * (`seeds[0]`, `seeds[1]`, ...) rather than launching N coroutines at once against a semaphore.
 *
 * Partial updates are decoupled from workers via a conflated [Channel] so workers never stall
 * behind UI dedup/merge work. Leading high-priority seeds (`index < immediatePublishCount`) and
 * the first resolved snapshot are published immediately; subsequent non-urgent bursts are
 * throttled by [partialPublishThrottleMs] and always publish the latest conflated snapshot.
 */
internal suspend fun <S, R> runPriorityNextUpWorkers(
    seeds: List<S>,
    concurrency: Int,
    workerDispatcher: CoroutineDispatcher = Dispatchers.IO,
    publisherDispatcher: CoroutineDispatcher = Dispatchers.Default,
    immediatePublishCount: Int = 4,
    partialPublishThrottleMs: Long = 250L,
    keyOf: (S) -> String,
    processSeed: suspend (S) -> R?,
    onPartialUpdate: suspend (List<R>) -> Unit
): List<R> {
    if (seeds.isEmpty()) return emptyList()

    val workerCount = minOf(concurrency.coerceAtLeast(1), seeds.size)
    val nextIndex = AtomicInteger(0)
    val resultsMutex = Mutex()
    val results = LinkedHashMap<String, R>(seeds.size)
    val updates = Channel<List<R>>(Channel.CONFLATED)
    val urgentPending = AtomicBoolean(false)

    return coroutineScope {
        val publisherJob: Job = launch(publisherDispatcher) {
            var hasPublished = false
            try {
                for (received in updates) {
                    var latest = received
                    val isUrgent = urgentPending.getAndSet(false)
                    if (hasPublished && !isUrgent && partialPublishThrottleMs > 0L) {
                        delay(partialPublishThrottleMs)
                        // After throttling, grab any newer conflated snapshot so we never
                        // publish stale intermediate state.
                        updates.tryReceive().getOrNull()?.let { newer ->
                            latest = newer
                        }
                        urgentPending.set(false)
                    }
                    onPartialUpdate(latest)
                    hasPublished = true
                }
            } catch (e: CancellationException) {
                throw e
            }
        }

        val workerJobs = List(workerCount) {
            launch(workerDispatcher) {
                while (true) {
                    val index = nextIndex.getAndIncrement()
                    if (index >= seeds.size) break

                    val seed = seeds[index]
                    val result = processSeed(seed)

                    if (result != null) {
                        val snapshot: List<R> = resultsMutex.withLock {
                            results[keyOf(seed)] = result
                            results.values.toList()
                        }
                        if (index < immediatePublishCount) {
                            urgentPending.set(true)
                        }
                        updates.trySend(snapshot)
                    }
                }
            }
        }

        try {
            workerJobs.joinAll()
        } finally {
            updates.close()
            publisherJob.cancelAndJoin()
        }

        resultsMutex.withLock { results.values.toList() }
    }
}
