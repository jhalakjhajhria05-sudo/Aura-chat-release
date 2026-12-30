package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.AgentAction
import com.example.core.AgentSettings
import com.example.core.ApprovalStatus
import com.example.core.EngineMode
import com.example.core.ExecutionStatus
import com.example.core.GuardVerdict
import com.example.core.ReasoningEffort
import com.example.core.RiskLevel
import com.example.core.StepUiModel
import com.example.core.UndoMetadata
import com.example.core.WebSource
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "chat_threads")
data class ChatThreadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatThreadEntity::class,
            parentColumns = ["id"],
            childColumns = ["threadId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("threadId")]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val threadId: Long,
    val role: String,
    val content: String,
    val thoughtSummary: String? = null,
    val engineUsed: String? = null,
    val latencyMs: Long = 0L,
    val sourcesJson: String = "[]",
    val followUpsJson: String = "[]",
    val runId: Long? = null,
    val imagePath: String? = null,
    val isError: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "task_runs")
data class TaskRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val prompt: String,
    val thought: String,
    val engineUsed: String,
    val createdAt: Long = System.currentTimeMillis(),
    val status: String
)

@Entity(
    tableName = "action_steps",
    foreignKeys = [
        ForeignKey(
            entity = TaskRunEntity::class,
            parentColumns = ["id"],
            childColumns = ["runId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("runId")]
)
data class ActionStepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val runId: Long,
    val stepIndex: Int,
    val actionType: String,
    val summary: String,
    val actionJson: String,
    val riskLevel: String,
    val guardReason: String,
    val blocked: Boolean,
    val approvalStatus: String,
    val executionStatus: String,
    val output: String?,
    val diffText: String?,
    val undoJson: String?,
    val isUndone: Boolean = false
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val engineMode: String = EngineMode.FIREBASE.name,
    val reasoningEffort: String = ReasoningEffort.FAST.name,
    val sarvamCloudModel: String = "",
    val localEndpointUrl: String = "",
    val localModelName: String = "",
    val themePreference: String = ThemePreference.LIGHT.name,
    val webSearchDefault: Boolean = false,
    val autoApproveLow: Boolean = true,
    val autoApproveMedium: Boolean = false,
    val customBlockedPaths: String = "",
    val customBlockedKeywords: String = ""
)

data class TaskRunWithSteps(
    val run: TaskRunEntity,
    val steps: List<StepUiModel>
) {
    val hasReversibleSteps: Boolean
        get() = steps.any { it.isReversible && !it.isUndone }

    val hasBlockedSteps: Boolean
        get() = steps.any { it.verdict.blocked }

    val allUndone: Boolean
        get() = steps.any { it.isReversible } && steps.filter { it.isReversible }.all { it.isUndone }
}

data class ChatThreadSummary(
    val id: Long,
    val title: String,
    val updatedAt: Long,
    val messageCount: Int,
    val preview: String
)

data class ChatMessageUiModel(
    val id: Long,
    val threadId: Long,
    val role: String,
    val content: String,
    val thoughtSummary: String?,
    val engineUsed: String?,
    val latencyMs: Long,
    val sources: List<WebSource> = emptyList(),
    val followUps: List<String> = emptyList(),
    val isError: Boolean,
    val imagePath: String? = null,
    val createdAt: Long,
    val linkedRun: TaskRunWithSteps? = null
)

@Dao
interface AuraDao {
    @Query("SELECT * FROM chat_threads ORDER BY updatedAt DESC LIMIT 60")
    fun observeThreads(): Flow<List<ChatThreadEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY createdAt ASC, id ASC")
    fun observeAllMessages(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAt ASC, id ASC")
    fun observeMessagesForThread(threadId: Long): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertThread(thread: ChatThreadEntity): Long

    @Query("UPDATE chat_threads SET updatedAt = :updatedAt WHERE id = :threadId")
    suspend fun touchThread(threadId: Long, updatedAt: Long)

    @Query("UPDATE chat_threads SET title = :title, updatedAt = :updatedAt WHERE id = :threadId")
    suspend fun updateThreadTitle(threadId: Long, title: String, updatedAt: Long)

    @Query("DELETE FROM chat_threads WHERE id = :threadId")
    suspend fun deleteThread(threadId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: Long)

    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId AND isError = 0 ORDER BY createdAt ASC, id ASC")
    suspend fun getMessagesOnce(threadId: Long): List<ChatMessageEntity>

    @Query("SELECT * FROM task_runs ORDER BY createdAt DESC LIMIT 100")
    fun observeRuns(): Flow<List<TaskRunEntity>>

    @Query("SELECT * FROM action_steps ORDER BY runId DESC, stepIndex ASC")
    fun observeAllSteps(): Flow<List<ActionStepEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRun(run: TaskRunEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSteps(steps: List<ActionStepEntity>): List<Long>

    @Query("UPDATE task_runs SET status = :status WHERE id = :runId")
    suspend fun updateRunStatus(runId: Long, status: String)

    @Query("UPDATE action_steps SET approvalStatus = :approval, executionStatus = :exec, output = :output, diffText = :diff, undoJson = :undoJson WHERE id = :stepId")
    suspend fun updateStepExecution(
        stepId: Long,
        approval: String,
        exec: String,
        output: String?,
        diff: String?,
        undoJson: String?
    )

    @Query("UPDATE action_steps SET approvalStatus = :approval WHERE id = :stepId")
    suspend fun updateStepApproval(stepId: Long, approval: String)

    @Query("UPDATE action_steps SET isUndone = 1, executionStatus = 'UNDONE', output = :output WHERE id = :stepId")
    suspend fun markStepUndone(stepId: Long, output: String)

    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun getSettingsOnce(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: AppSettingsEntity)
}

@Database(
    entities = [
        ChatThreadEntity::class,
        ChatMessageEntity::class,
        TaskRunEntity::class,
        ActionStepEntity::class,
        AppSettingsEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AuraDatabase : RoomDatabase() {
    abstract fun auraDao(): AuraDao

    companion object {
        @Volatile
        private var INSTANCE: AuraDatabase? = null

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN imagePath TEXT")
            }
        }

        fun getInstance(context: Context): AuraDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AuraDatabase::class.java,
                    "aura_agent.db"
                ).addMigrations(MIGRATION_4_5)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}

class AuraRepository(private val dao: AuraDao) {
    val history: Flow<List<TaskRunWithSteps>> = combine(
        dao.observeRuns(),
        dao.observeAllSteps()
    ) { runs, allSteps ->
        val grouped = allSteps.groupBy { it.runId }
        runs.map { run ->
            val mappedSteps = grouped[run.id].orEmpty().mapNotNull { it.toUiModel() }
            TaskRunWithSteps(run = run, steps = mappedSteps)
        }
    }

    val threadSummaries: Flow<List<ChatThreadSummary>> = combine(
        dao.observeThreads(),
        dao.observeAllMessages()
    ) { threads, messages ->
        val grouped = messages.groupBy { it.threadId }
        threads.map { t ->
            val list = grouped[t.id].orEmpty()
            val last = list.lastOrNull()
            ChatThreadSummary(
                id = t.id,
                title = t.title,
                updatedAt = t.updatedAt,
                messageCount = list.size,
                preview = last?.content?.replace("\n", " ")?.take(72) ?: "Empty conversation"
            )
        }
    }

    fun observeThreadMessages(threadId: Long): Flow<List<ChatMessageUiModel>> = combine(
        dao.observeMessagesForThread(threadId),
        history
    ) { messages, runs ->
        val runMap = runs.associateBy { it.run.id }
        messages.map { m ->
            ChatMessageUiModel(
                id = m.id,
                threadId = m.threadId,
                role = m.role,
                content = m.content,
                thoughtSummary = m.thoughtSummary,
                engineUsed = m.engineUsed,
                latencyMs = m.latencyMs,
                sources = decodeWebSources(m.sourcesJson),
                followUps = decodeFollowUps(m.followUpsJson),
                isError = m.isError,
                imagePath = m.imagePath,
                createdAt = m.createdAt,
                linkedRun = m.runId?.let { runMap[it] }
            )
        }
    }

    val settings: Flow<AgentSettings> = dao.observeSettings().map { entity ->
        entity?.toModel() ?: AgentSettings()
    }

    suspend fun getSettingsOnce(): AgentSettings =
        dao.getSettingsOnce()?.toModel() ?: AgentSettings()

    suspend fun saveSettings(settings: AgentSettings) {
        dao.saveSettings(
            AppSettingsEntity(
                id = 1,
                engineMode = settings.engineMode.name,
                reasoningEffort = settings.reasoningEffort.name,
                sarvamCloudModel = "",
                localEndpointUrl = "",
                localModelName = "",
                themePreference = settings.themePreference.name,
                webSearchDefault = settings.webSearchDefault,
                autoApproveLow = settings.autoApproveLow,
                autoApproveMedium = settings.autoApproveMedium,
                customBlockedPaths = settings.customBlockedPaths,
                customBlockedKeywords = settings.customBlockedKeywords
            )
        )
    }

    suspend fun createThread(title: String = "New Topic"): Long =
        dao.insertThread(ChatThreadEntity(title = title))

    suspend fun deleteThread(threadId: Long) = dao.deleteThread(threadId)

    suspend fun renameThreadTopic(threadId: Long, topic: String) {
        val clean = topic.trim().replace(Regex("\\s+"), " ").take(48)
        if (clean.isNotBlank()) {
            dao.updateThreadTitle(threadId, clean, System.currentTimeMillis())
        }
    }

    suspend fun renameThreadIfDefault(threadId: Long, firstPrompt: String) {
        val stop = setOf(
            "please", "can", "you", "make", "create", "build", "write", "search", "find",
            "the", "for", "and", "with", "about", "from", "into", "that", "this", "what",
            "how", "why", "when", "where", "tell", "me", "my", "on", "in", "to", "a", "an", "is"
        )
        val keywords = Regex("[A-Za-z0-9]{3,}")
            .findAll(firstPrompt)
            .map { it.value }
            .filter { it.lowercase() !in stop }
            .take(3)
            .map { it.replaceFirstChar { ch -> ch.uppercase() } }
            .toList()
        val title = if (keywords.isNotEmpty()) {
            keywords.joinToString(" ")
        } else {
            "General Chat"
        }
        dao.updateThreadTitle(threadId, title, System.currentTimeMillis())
    }

    suspend fun addMessage(
        threadId: Long,
        role: String,
        content: String,
        thoughtSummary: String? = null,
        engineUsed: String? = null,
        latencyMs: Long = 0L,
        sources: List<WebSource> = emptyList(),
        followUps: List<String> = emptyList(),
        runId: Long? = null,
        imagePath: String? = null,
        isError: Boolean = false
    ): Long {
        val id = dao.insertMessage(
            ChatMessageEntity(
                threadId = threadId,
                role = role,
                content = content,
                thoughtSummary = thoughtSummary,
                engineUsed = engineUsed,
                latencyMs = latencyMs,
                sourcesJson = encodeWebSources(sources),
                followUpsJson = encodeFollowUps(followUps),
                runId = runId,
                imagePath = imagePath,
                isError = isError
            )
        )
        dao.touchThread(threadId, System.currentTimeMillis())
        return id
    }

    suspend fun deleteMessage(messageId: Long) = dao.deleteMessage(messageId)

    suspend fun getHistoryMessages(threadId: Long): List<ChatMessageEntity> =
        dao.getMessagesOnce(threadId)

    suspend fun createRun(
        prompt: String,
        thought: String,
        engineUsed: String,
        steps: List<StepUiModel>
    ): Pair<Long, List<StepUiModel>> {
        val runId = dao.insertRun(
            TaskRunEntity(
                prompt = prompt,
                thought = thought,
                engineUsed = engineUsed,
                status = "PLANNED"
            )
        )
        val entities = steps.map { step ->
            ActionStepEntity(
                runId = runId,
                stepIndex = step.stepIndex,
                actionType = step.action.typeName,
                summary = step.action.summary(),
                actionJson = step.actionJson,
                riskLevel = step.verdict.riskLevel.name,
                guardReason = step.verdict.reason,
                blocked = step.verdict.blocked,
                approvalStatus = step.verdict.status.name,
                executionStatus = step.executionStatus.name,
                output = step.output,
                diffText = step.diffText,
                undoJson = step.undoMetadata?.toJson(),
                isUndone = step.isUndone
            )
        }
        val ids = dao.insertSteps(entities)
        val withIds = steps.mapIndexed { i, step -> step.copy(id = ids.getOrElse(i) { 0L }) }
        return runId to withIds
    }

    suspend fun updateStep(step: StepUiModel) {
        if (step.id == 0L) return
        dao.updateStepExecution(
            stepId = step.id,
            approval = step.verdict.status.name,
            exec = step.executionStatus.name,
            output = step.output,
            diff = step.diffText,
            undoJson = step.undoMetadata?.toJson()
        )
    }

    suspend fun updateStepApproval(stepId: Long, approval: ApprovalStatus) {
        if (stepId == 0L) return
        dao.updateStepApproval(stepId, approval.name)
    }

    suspend fun updateRunStatus(runId: Long, status: String) {
        if (runId == 0L) return
        dao.updateRunStatus(runId, status)
    }

    suspend fun markStepUndone(stepId: Long, output: String) {
        if (stepId == 0L) return
        dao.markStepUndone(stepId, output)
    }

    private fun ActionStepEntity.toUiModel(): StepUiModel? {
        val action = runCatching {
            AgentAction.fromJsonObject(JSONObject(actionJson))
        }.getOrNull() ?: return null
        val undoMeta = UndoMetadata.fromJson(undoJson)
        return StepUiModel(
            id = id,
            stepIndex = stepIndex,
            action = action,
            actionJson = actionJson,
            verdict = GuardVerdict(
                riskLevel = runCatching { RiskLevel.valueOf(riskLevel) }.getOrDefault(RiskLevel.MEDIUM),
                blocked = blocked,
                reason = guardReason,
                status = runCatching { ApprovalStatus.valueOf(approvalStatus) }.getOrDefault(ApprovalStatus.PENDING_USER)
            ),
            executionStatus = runCatching { ExecutionStatus.valueOf(executionStatus) }.getOrDefault(ExecutionStatus.PENDING),
            output = output,
            diffText = diffText,
            undoMetadata = undoMeta,
            isReversible = undoMeta != null,
            isUndone = isUndone
        )
    }

    private fun AppSettingsEntity.toModel(): AgentSettings = AgentSettings(
        engineMode = runCatching { EngineMode.valueOf(engineMode) }.getOrDefault(EngineMode.FIREBASE),
        reasoningEffort = runCatching { ReasoningEffort.valueOf(reasoningEffort) }.getOrDefault(ReasoningEffort.FAST),
        themePreference = runCatching { ThemePreference.valueOf(themePreference) }.getOrDefault(ThemePreference.LIGHT),
        webSearchDefault = webSearchDefault,
        autoApproveLow = autoApproveLow,
        autoApproveMedium = autoApproveMedium,
        customBlockedPaths = customBlockedPaths,
        customBlockedKeywords = customBlockedKeywords
    )

    private fun encodeWebSources(sources: List<WebSource>): String {
        val arr = JSONArray()
        sources.forEach { src ->
            arr.put(
                JSONObject()
                    .put("title", src.title)
                    .put("url", src.url)
                    .put("snippet", src.snippet)
                    .put("domain", src.domain)
            )
        }
        return arr.toString()
    }

    private fun decodeWebSources(json: String): List<WebSource> = runCatching {
        val arr = JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val url = obj.optString("url")
                if (url.isNotBlank()) {
                    add(
                        WebSource(
                            title = obj.optString("title"),
                            url = url,
                            snippet = obj.optString("snippet"),
                            domain = obj.optString("domain").ifBlank { WebSource.extractDomain(url) }
                        )
                    )
                }
            }
        }
    }.getOrDefault(emptyList())

    private fun encodeFollowUps(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeFollowUps(json: String): List<String> = runCatching {
        val arr = JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotBlank()) add(item)
            }
        }
    }.getOrDefault(emptyList())
}
