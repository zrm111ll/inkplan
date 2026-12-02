package com.inkplan.handwriting.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface InkPlanDao {

    @Query(
        """
        SELECT * FROM tasks
        WHERE date = :date
        ORDER BY isDone ASC,
                 CASE WHEN startTime IS NULL THEN 1 ELSE 0 END ASC,
                 startTime ASC,
                 priority DESC,
                 sortOrder ASC,
                 id ASC
        """
    )
    fun observeTasksByDate(date: String): Flow<List<TodoTaskEntity>>

    @Query(
        """
        SELECT * FROM tasks
        WHERE date BETWEEN :startDate AND :endDate
        ORDER BY date ASC,
                 isDone ASC,
                 CASE WHEN startTime IS NULL THEN 1 ELSE 0 END ASC,
                 startTime ASC,
                 priority DESC,
                 id ASC
        """
    )
    fun observeTasksBetween(startDate: String, endDate: String): Flow<List<TodoTaskEntity>>

    @Query(
        """
        SELECT * FROM tasks
        WHERE date < :beforeDate AND isDone = 0
        ORDER BY date DESC, priority DESC, id ASC
        """
    )
    fun observeOverdueUnfinished(beforeDate: String): Flow<List<TodoTaskEntity>>

    @Query(
        """
        SELECT * FROM tasks
        WHERE title LIKE '%' || :query || '%' OR note LIKE '%' || :query || '%'
        ORDER BY isDone ASC, date DESC, id DESC
        """
    )
    fun searchTasks(query: String): Flow<List<TodoTaskEntity>>

    @Query("SELECT * FROM scan_batches ORDER BY createdAt DESC LIMIT 50")
    fun observeScanBatches(): Flow<List<ScanBatchEntity>>

    @Query("SELECT * FROM tasks ORDER BY date ASC, id ASC")
    suspend fun getAllTasksOnce(): List<TodoTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TodoTaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TodoTaskEntity>): List<Long>

    @Update
    suspend fun updateTask(task: TodoTaskEntity)

    @Delete
    suspend fun deleteTask(task: TodoTaskEntity)

    @Query("UPDATE tasks SET isDone = :done, completedAt = :completedAt WHERE id = :id")
    suspend fun setTaskDone(id: Long, done: Boolean, completedAt: Long?)

    @Query("UPDATE tasks SET date = :targetDate WHERE id IN (:ids)")
    suspend fun carryOverTasksToDate(ids: List<Long>, targetDate: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScanBatch(batch: ScanBatchEntity): Long

    @Delete
    suspend fun deleteScanBatch(batch: ScanBatchEntity)

    @Query("DELETE FROM tasks")
    suspend fun clearAllTasks()
}
