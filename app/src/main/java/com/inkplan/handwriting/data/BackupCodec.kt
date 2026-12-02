package com.inkplan.handwriting.data

import org.json.JSONArray
import org.json.JSONObject

object BackupCodec {
    private const val FORMAT_VERSION = 1

    fun exportTasksToJson(tasks: List<TodoTaskEntity>): String {
        val root = JSONObject()
        root.put("app", "INKPLAN")
        root.put("version", FORMAT_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        val array = JSONArray()
        for (task in tasks) {
            val item = JSONObject()
            item.put("date", task.date)
            item.put("title", task.title)
            item.put("note", task.note)
            item.put("startTime", task.startTime ?: JSONObject.NULL)
            item.put("endTime", task.endTime ?: JSONObject.NULL)
            item.put("isDone", task.isDone)
            item.put("completedAt", task.completedAt ?: JSONObject.NULL)
            item.put("priority", task.priority)
            item.put("category", task.category)
            item.put("reminderEnabled", task.reminderEnabled)
            item.put("sortOrder", task.sortOrder)
            item.put("source", task.source)
            item.put("createdAt", task.createdAt)
            array.put(item)
        }
        root.put("tasks", array)
        return root.toString(2)
    }

    fun importTasksFromJson(jsonText: String): List<TodoTaskEntity> {
        val root = JSONObject(jsonText)
        val array = root.optJSONArray("tasks")
            ?: throw IllegalArgumentException("备份文件缺少 tasks 数组")
        val list = mutableListOf<TodoTaskEntity>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val date = obj.optString("date").trim()
            val title = obj.optString("title").trim()
            if (date.isBlank() || title.isBlank()) continue
            val startRaw = if (obj.isNull("startTime")) null else obj.optString("startTime")
            val endRaw = if (obj.isNull("endTime")) null else obj.optString("endTime")
            val completedAt = if (obj.isNull("completedAt")) null else obj.optLong("completedAt")
            list.add(
                TodoTaskEntity(
                    date = date,
                    title = title,
                    note = obj.optString("note", ""),
                    startTime = DateUtils.normalizeTimeHHmm(startRaw),
                    endTime = DateUtils.normalizeTimeHHmm(endRaw),
                    isDone = obj.optBoolean("isDone", false),
                    completedAt = completedAt,
                    priority = obj.optInt("priority", TaskPriority.MEDIUM.level)
                        .coerceIn(TaskPriority.LOW.level, TaskPriority.HIGH.level),
                    category = obj.optString("category", "日程")
                        .takeIf { it.isNotBlank() } ?: "日程",
                    reminderEnabled = obj.optBoolean("reminderEnabled", false),
                    sortOrder = obj.optInt("sortOrder", i),
                    source = obj.optString("source", TaskSource.MANUAL),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            )
        }
        return list
    }
}
