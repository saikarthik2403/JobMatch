package com.jobmatch.app.domain.dedup

import com.jobmatch.app.domain.model.JobPosting

object JobDeduplicator {

    fun buildDedupKey(job: JobPosting): String {
        val title = normalizePart(job.title)
        val company = normalizePart(job.company)
        val location = normalizePart(job.location)
        return "$title|$company|$location"
    }

    /**
     * Deduplicates on normalised title + company + location, keeping the version
     * with the longest description (and preserving existing tracker metadata if merging).
     */
    fun deduplicate(jobs: List<JobPosting>): List<JobPosting> {
        val winners = linkedMapOf<String, JobPosting>()
        for (job in jobs) {
            val key = buildDedupKey(job)
            val existing = winners[key]
            if (existing == null || job.description.length > existing.description.length) {
                winners[key] = job
            }
        }
        return winners.values.toList()
    }

    private fun normalizePart(value: String): String = value
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()
}
