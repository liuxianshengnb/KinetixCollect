package com.kinetix.collect.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.kinetix.collect.data.local.CollectionRecordEntity
import com.kinetix.collect.data.local.OperatorProfile
import com.kinetix.collect.data.local.SavedDeviceEntity
import com.kinetix.collect.data.local.TaskEntity
import com.kinetix.collect.data.local.TaskSource
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LogExporter {

    fun exportToJsonFile(
        context: Context,
        profile: OperatorProfile,
        tasks: List<TaskEntity>,
        records: List<CollectionRecordEntity>,
        devices: List<SavedDeviceEntity>
    ): File {
        val root = JSONObject().apply {
            put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(Date()))
            put("operator", JSONObject().apply {
                put("displayName", profile.displayName)
                put("operatorId", profile.operatorId)
                put("endpointUrl", profile.endpointUrl)
            })
            put("tasks", JSONArray().apply {
                tasks.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("category", t.category)
                        put("hardwareModel", t.hardwareModel)
                        put("targetCount", t.targetCount)
                        put("collectedCount", t.collectedCount)
                        put("difficultyStars", t.difficultyStars)
                        put("deadlineMillis", t.deadlineMillis ?: JSONObject.NULL)
                        put("status", t.status.name)
                        put("source", t.source.name)
                        put("isClaimed", t.isClaimed)
                    })
                }
            })
            put("collectionRecords", JSONArray().apply {
                records.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("taskId", r.taskId)
                        put("taskTitle", r.taskTitleSnapshot)
                        put("deviceName", r.deviceName)
                        put("deviceAddress", r.deviceAddress)
                        put("durationSeconds", r.durationSeconds)
                        put("mode", r.mode.name)
                        put("timestampMillis", r.timestampMillis)
                    })
                }
            })
            put("savedDevices", JSONArray().apply {
                devices.forEach { d ->
                    put(JSONObject().apply {
                        put("address", d.address)
                        put("name", d.name)
                        put("modelTag", d.modelTag)
                        put("protocol", d.protocol.name)
                        put("lastRssi", d.lastRssi)
                    })
                }
            })
        }

        val dir = File(context.cacheDir, "logs").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(dir, "kinetix_collect_log_$stamp.json")
        outFile.writeText(root.toString(2), Charsets.UTF_8)
        return outFile
    }

    fun shareLogFile(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "KinetixCollect 采集日志导出")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "导出并分享日志"))
    }

    fun parseTasksFromJson(rawJson: String): List<TaskEntity> {
        val trimmed = rawJson.trim()
        val array = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            JSONObject(trimmed).optJSONArray("tasks") ?: JSONArray()
        }
        val result = mutableListOf<TaskEntity>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val title = obj.optString("title").trim()
            if (title.isEmpty()) continue
            val source = runCatching {
                TaskSource.valueOf(obj.optString("source", TaskSource.OFFICIAL.name))
            }.getOrDefault(TaskSource.OFFICIAL)
            result.add(
                TaskEntity(
                    title = title,
                    category = obj.optString("category", "通用").ifBlank { "通用" },
                    hardwareModel = obj.optString("hardwareModel", "未指定").ifBlank { "未指定" },
                    targetCount = obj.optInt("targetCount", 50).coerceAtLeast(1),
                    difficultyStars = obj.optInt("difficultyStars", 3).coerceIn(1, 5),
                    deadlineMillis = if (obj.isNull("deadlineMillis")) null else obj.optLong("deadlineMillis"),
                    source = source,
                    isClaimed = obj.optBoolean("isClaimed", false),
                    notes = obj.optString("notes", "")
                )
            )
        }
        return result
    }
}
