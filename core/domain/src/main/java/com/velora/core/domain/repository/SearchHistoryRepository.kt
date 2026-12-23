package com.velora.core.domain.repository

import kotlinx.coroutines.flow.Flow

/** Recent search queries, newest first, capped at a small fixed size. */
interface SearchHistoryRepository {

    fun observeHistory(): Flow<List<String>>

    suspend fun addQuery(query: String)

    suspend fun clear()
}
