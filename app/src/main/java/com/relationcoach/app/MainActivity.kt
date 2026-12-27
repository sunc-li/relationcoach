package com.relationcoach.app

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.widget.Button as AndroidButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView as AndroidTextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CoachApp : Application() {
    val db: AppDatabase by lazy {
        Room.databaseBuilder(applicationContext, AppDatabase::class.java, "relation_coach.db")
            .fallbackToDestructiveMigration()
            .build()
    }
}

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val contactId: String,
    val displayName: String,
    val basicInfo: String = "",
    val interests: String = "",
    val personality: String = "",
    val speakingStyle: String = "",
    val relationStage: String = "初识",
    val relationDesc: String = "",
    val keyMilestones: String = "",
    val typeTag: String = "待观察",
    val riskLevel: String = "低",
    val strategy: String = "",
    val atmosphereScore: Int = 60,
    val updatedAt: Long = System.currentTimeMillis(),
    val typeOverridden: Boolean = false
)

@Entity(tableName = "practice")
data class PracticeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactId: String,
    val role: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "reviews")
data class ReviewEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactId: String,
    val pros: String,
    val cons: String,
    val advice: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "red_flags")
data class RedFlagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactId: String,
    val signal: String,
    val riskLevel: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "style_samples")
data class StyleSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactId: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "behavior_logs")
data class BehaviorLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactId: String,
    val typeTag: String,
    val riskLevel: String,
    val stage: String,
    val score: Int,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "feature_flags")
data class FeatureFlagEntity(
    @PrimaryKey val flagKey: String,
    val enabled: Boolean,
    val localOverride: Boolean = false
)

@Entity(tableName = "check_ins")
data class CheckInEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactId: String,
    val date: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class Suggestion(val tone: String, val text: String, val reason: String)
data class ReviewResult(val pros: List<String>, val cons: List<String>, val advice: String)
data class PhotoScoreResult(
    val dimensions: Map<String, Int>,
    val advice: String,
    val disclaimer: String = "AI 建议仅供参考"
)

data class Advice(
    val typeTag: String,
    val riskLevel: String,
    val relationStage: String,
    val strategy: String,
    val atmosphereScore: Int,
    val interestReason: String,
    val tensionTiming: String,
    val typeBasis: List<String>,
    val suggestions: List<Suggestion>,
    val review: ReviewResult? = null,
    val openers: List<String> = emptyList(),
    val reactivation: String = "",
    val momentAdvice: String = "",
    val photoAdvice: String = ""
)

@Dao
interface AppDao {
    @Query("SELECT * FROM profiles ORDER BY updatedAt DESC")
    suspend fun getAllProfiles(): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE contactId = :id LIMIT 1")
    suspend fun getProfile(id: String): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: ProfileEntity)

    @Query("DELETE FROM profiles WHERE contactId = :id")
    suspend fun deleteProfile(id: String)

    @Query("SELECT * FROM practice WHERE contactId = :contactId ORDER BY timestamp ASC")
    suspend fun getPractice(contactId: String): List<PracticeEntity>

    @Query("SELECT * FROM practice ORDER BY timestamp ASC")
    suspend fun getAllPractices(): List<PracticeEntity>

    @Insert
    suspend fun insertPractice(item: PracticeEntity)

    @Query("DELETE FROM practice WHERE contactId = :contactId")
    suspend fun deletePractice(contactId: String)

    @Query("SELECT * FROM reviews WHERE contactId = :contactId ORDER BY timestamp DESC")
    suspend fun getReviews(contactId: String): List<ReviewEntity>

    @Query("SELECT * FROM reviews ORDER BY timestamp DESC")
    suspend fun getAllReviews(): List<ReviewEntity>

    @Insert
    suspend fun insertReview(item: ReviewEntity)

    @Query("DELETE FROM reviews WHERE contactId = :contactId")
    suspend fun deleteReviews(contactId: String)

    @Query("SELECT * FROM red_flags WHERE contactId = :contactId ORDER BY timestamp DESC")
    suspend fun getRedFlags(contactId: String): List<RedFlagEntity>

    @Query("SELECT * FROM red_flags ORDER BY timestamp DESC")
    suspend fun getAllRedFlags(): List<RedFlagEntity>

    @Insert
    suspend fun insertRedFlag(item: RedFlagEntity)

    @Query("DELETE FROM red_flags WHERE contactId = :contactId")
    suspend fun deleteRedFlags(contactId: String)

    @Query("SELECT * FROM style_samples WHERE contactId = :contactId ORDER BY timestamp DESC")
    suspend fun getStyleSamples(contactId: String): List<StyleSampleEntity>

    @Query("SELECT * FROM style_samples ORDER BY timestamp DESC")
    suspend fun getAllStyleSamples(): List<StyleSampleEntity>

    @Insert
    suspend fun insertStyleSample(item: StyleSampleEntity)

    @Query("DELETE FROM style_samples WHERE contactId = :contactId")
    suspend fun deleteStyleSamples(contactId: String)

    @Query("SELECT * FROM behavior_logs WHERE contactId = :contactId ORDER BY timestamp DESC")
    suspend fun getBehaviorLogs(contactId: String): List<BehaviorLogEntity>

    @Query("SELECT * FROM behavior_logs ORDER BY timestamp DESC")
    suspend fun getAllBehaviorLogs(): List<BehaviorLogEntity>

    @Insert
    suspend fun insertBehaviorLog(item: BehaviorLogEntity)

    @Query("DELETE FROM behavior_logs WHERE contactId = :contactId")
    suspend fun deleteBehaviorLogs(contactId: String)

    @Query("SELECT * FROM feature_flags")
    suspend fun getAllFlags(): List<FeatureFlagEntity>

    @Query("SELECT * FROM feature_flags WHERE flagKey = :key LIMIT 1")
    suspend fun getFlag(key: String): FeatureFlagEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlag(flag: FeatureFlagEntity)

    @Query("SELECT * FROM check_ins WHERE contactId = :contactId ORDER BY timestamp DESC")
    suspend fun getCheckIns(contactId: String): List<CheckInEntity>

    @Query("SELECT * FROM check_ins ORDER BY timestamp DESC")
    suspend fun getAllCheckIns(): List<CheckInEntity>

    @Insert
    suspend fun insertCheckIn(item: CheckInEntity)

    @Query("DELETE FROM check_ins WHERE contactId = :contactId")
    suspend fun deleteCheckIns(contactId: String)

    @Query("DELETE FROM profiles")
    suspend fun clearProfiles()

    @Query("DELETE FROM practice")
    suspend fun clearPractices()

    @Query("DELETE FROM reviews")
    suspend fun clearReviews()

    @Query("DELETE FROM red_flags")
    suspend fun clearRedFlags()

    @Query("DELETE FROM style_samples")
    suspend fun clearStyleSamples()

    @Query("DELETE FROM behavior_logs")
    suspend fun clearBehaviorLogs()

    @Query("DELETE FROM check_ins")
    suspend fun clearCheckIns()

    @Query("DELETE FROM feature_flags")
    suspend fun clearFlags()

    @Transaction
    suspend fun deleteContactCascade(id: String) {
        deleteProfile(id)
        deletePractice(id)
        deleteReviews(id)
        deleteRedFlags(id)
        deleteStyleSamples(id)
        deleteBehaviorLogs(id)
        deleteCheckIns(id)
    }

    @Transaction
    suspend fun clearAllData() {
        clearProfiles()
        clearPractices()
        clearReviews()
        clearRedFlags()
        clearStyleSamples()
        clearBehaviorLogs()
        clearCheckIns()
        clearFlags()
    }
}

@Database(
    entities = [
        ProfileEntity::class,
        PracticeEntity::class,
        ReviewEntity::class,
        RedFlagEntity::class,
        StyleSampleEntity::class,
        BehaviorLogEntity::class,
        FeatureFlagEntity::class,
        CheckInEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao
}

data class AiSettings(
    val endpoint: String,
    val apiKey: String,
    val model: String,
    val syncEndpoint: String,
    val remoteConfigUrl: String
)

object SettingsStore {
    private const val PREF = "coach_settings"
    private const val KEY_ENDPOINT = "endpoint"
    private const val KEY_API_KEY = "api_key"
    private const val KEY_MODEL = "model"
    private const val KEY_SYNC = "sync_endpoint"
    private const val KEY_REMOTE = "remote_config_url"
    private const val KEY_CURRENT = "current_contact"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun load(context: Context): AiSettings {
        val p = prefs(context)
        return AiSettings(
            endpoint = p.getString(KEY_ENDPOINT, "") ?: "",
            apiKey = p.getString(KEY_API_KEY, "") ?: "",
            model = p.getString(KEY_MODEL, "gpt-4o-mini") ?: "gpt-4o-mini",
            syncEndpoint = p.getString(KEY_SYNC, "") ?: "",
            remoteConfigUrl = p.getString(KEY_REMOTE, "") ?: ""
        )
    }

    fun save(context: Context, settings: AiSettings) {
        prefs(context).edit()
            .putString(KEY_ENDPOINT, settings.endpoint)
            .putString(KEY_API_KEY, settings.apiKey)
            .putString(KEY_MODEL, settings.model)
            .putString(KEY_SYNC, settings.syncEndpoint)
            .putString(KEY_REMOTE, settings.remoteConfigUrl)
            .apply()
    }

    fun currentContactId(context: Context): String? =
        prefs(context).getString(KEY_CURRENT, null)

    fun setCurrentContactId(context: Context, id: String) {
        prefs(context).edit().putString(KEY_CURRENT, id).apply()
    }
}

object Engine {
    private val moneyRegex = Regex("红包|转账|礼物|充值|刷|打赏|投资|点歌|上麦|冲榜|任务|买")
    private val coldRegex = Regex("嗯|哦|忙|再说|改天|好的")
    private val warmRegex = Regex("你呢|然后呢|好呀|期待|喜欢|开心|晚安|早安|哈哈")
    private val identityRegex = Regex("主播|语音厅|厅|直播间|上麦|冲榜")

    fun analyze(profile: ProfileEntity, chat: String, mood: String, tone: String): Advice {
        val text = chat.trim()
        val hasMoney = moneyRegex.containsMatchIn(text)
        val hasCold = text.length < 18 && coldRegex.containsMatchIn(text)
        val hasWarm = warmRegex.containsMatchIn(text)

        val basis = mutableListOf<String>()
        if (hasMoney) basis.add("命中利益/费用词")
        if (identityRegex.containsMatchIn(profile.basicInfo + profile.speakingStyle + text)) {
            basis.add("命中主播/语音厅身份词")
        }
        if (hasWarm) basis.add("出现延续话题正向词")
        if (hasCold) basis.add("回复偏短/回避延续")
        if (basis.isEmpty()) basis.add("当前无明显风险词，按互动节奏判断")

        var typeTag = profile.typeTag
        var risk = profile.riskLevel
        if (!profile.typeOverridden) {
            if (hasMoney && typeTag == "待观察") {
                typeTag = "疑似话术利益型"
                risk = if (risk == "低") "中" else risk
            }
            if (hasMoney && identityRegex.containsMatchIn(profile.basicInfo + profile.speakingStyle + text)) {
                typeTag = "主播或语音厅从业者"
                if (risk == "低") risk = "中"
            }
        }

        var score = profile.atmosphereScore
        if (hasWarm) score = (score + 8).coerceAtMost(95)
        if (hasCold) score = (score - 7).coerceAtLeast(25)
        if (hasMoney) score = (score - 5).coerceAtLeast(20)

        var stage = profile.relationStage
        if (score >= 78 && (stage == "初识" || stage == "熟悉")) stage = "暧昧升温"
        if (score < 38) stage = "需降频观察"

        val safe = risk == "高" || typeTag == "疑似话术利益型"
        val strategy = when {
            safe -> "高警惕：不转账、不刷礼物、不透露隐私，先核验身份与意图。"
            typeTag == "主播或语音厅从业者" -> "区分工作互动与私人意愿，不因打赏/榜单推进私人边界。"
            stage == "暧昧升温" -> "可适度表达专属感与克制暧昧，同时给明确退路。"
            stage == "需降频观察" -> "降低频率，停止追加投入，观察对方是否主动。"
            else -> "用共同兴趣和低压力开放提问延续对话，避免查户口。"
        }

        val tension = when {
            safe -> "风险偏高：暂停任何亲密/利益推进，优先核验身份与意图。"
            (stage == "熟悉" || stage == "暧昧升温") && score >= 68 ->
                "时机偏合适：可轻度克制暧昧试探，并观察对方是否接球。"
            else -> "当前不建议强推暧昧/性张力，先稳住互动节奏。"
        }

        val reason = when {
            hasWarm -> "对方出现延续话题/正向情绪词，互动意愿较高。"
            hasCold -> "回复偏短或回避延续话题，当前窗口一般。"
            else -> "互动中性，适合轻量试探而非强推进。"
        }

        val suggestions = mutableListOf<Suggestion>()
        if (safe) {
            suggestions.add(Suggestion("稳重核实", "涉及费用/充值的活动我先不参与；正常聊天可以聊聊日常。", "优先明确边界，避免被话术带节奏。"))
            suggestions.add(Suggestion("低压力观察", "先不聊活动啦，你平时下班一般喜欢做什么？", "把话题拉回真实生活信息。"))
            suggestions.add(Suggestion("身份核验", "我比较慢热，先多了解下真实生活状态，视频/见面方便再说。", "用现实锚点核验身份。"))
        } else if (stage == "需降频观察" || score < 42) {
            suggestions.add(Suggestion("自然降频", "看你最近挺忙的，先不打扰啦，有空再聊～", "低投入窗口主动收尾，保留体面。"))
            suggestions.add(Suggestion("轻量激活", "刚看到一个挺像你风格的段子，晚点发你哈哈。", "低压力分享重启话题。"))
            suggestions.add(Suggestion("边界确认", "我可能偶尔说话直接一点，如果你觉得节奏太快随时说。", "主动确认边界。"))
        } else {
            val natural = when (tone) {
                "幽默" -> "你这句差点把我整不会了，展开讲讲？"
                "稳重" -> "听起来你今天确实有点累。不用急着回，等你想说的时候我在。"
                "暧昧克制" -> if (stage == "暧昧升温") "跟你聊天挺容易上头的，不过我比较慢热，先一点点来。" else "感觉你还挺会接话的，再多聊几次我可能要习惯了。"
                else -> "最近有没有什么让你觉得还挺开心的小事？"
            }
            suggestions.add(Suggestion(tone, natural, "贴合当前语气偏好，用低压力表达延续互动。"))
            suggestions.add(Suggestion("推进一步", if (stage == "暧昧升温") "这话题线下聊应该更有意思，哪天有空一起喝杯咖啡？" else "你平时喜欢喝咖啡还是茶？下次可以顺路带一杯。", "把线上互动转为低压力现实锚点。"))
            suggestions.add(Suggestion("边界确认", "我可能偶尔说话直接一点，如果你觉得节奏太快随时说，我会收。", "暧昧推进必须给退路。"))
        }

        return Advice(
            typeTag = typeTag,
            riskLevel = risk,
            relationStage = stage,
            strategy = strategy,
            atmosphereScore = score,
            interestReason = reason,
            tensionTiming = tension,
            typeBasis = basis,
            suggestions = suggestions,
            review = buildReview(text, mood, tone, profile),
            openers = generateOpener(profile),
            reactivation = reactivation(profile),
            momentAdvice = momentAdvice("", profile),
            photoAdvice = photoReply("", profile)
        )
    }

    fun buildReview(chat: String, mood: String, tone: String, profile: ProfileEntity): ReviewResult {
        val text = chat.trim()
        val qCount = Regex("[？?]").findAll(text).count()
        val pros = mutableListOf<String>()
        val cons = mutableListOf<String>()
        if (text.length > 40) pros.add("提供了足够上下文") else cons.add("聊天样本偏短")
        if (qCount in 1..3) pros.add("提问数量适中") else if (qCount > 3) cons.add("提问偏多")
        if (Regex("谢谢|辛苦|晚安|早安").containsMatchIn(text)) pros.add("有礼貌与收尾意识")
        if (profile.riskLevel != "低") cons.add("当前对象风险不低")
        if (pros.isEmpty()) pros.add("互动整体正常")
        if (cons.isEmpty()) cons.add("暂无明显硬伤")
        val advice = when {
            profile.riskLevel == "高" || profile.typeTag == "疑似话术利益型" -> "停止利益追加，只做身份核验与边界确认。"
            profile.atmosphereScore > 70 -> "保持节奏，可尝试轻量线下锚点，但仍给退路。"
            else -> "减少连续追问，改用分享+开放式问题。"
        }
        return ReviewResult(pros, cons, advice)
    }

    fun generateOpener(profile: ProfileEntity): List<String> {
        val it = profile.interests.ifBlank { "日常" }
        return listOf(
            "刚看到一家不错的店/内容，突然想到你之前提到的$it，你最近还有在弄这个吗？",
            "来交作业了，关于$it有个问题想听听你的意见。",
            "不急着回，看到个东西挺适合你风格的，分享给你。"
        )
    }

    fun reactivation(profile: ProfileEntity): String {
        if (profile.riskLevel == "高" || profile.typeTag == "疑似话术利益型") {
            return "当前风险偏高：不建议主动追加投入。若对方主动联系，只做身份/意图核验，不转账不充值。"
        }
        return "1. 48小时后轻量分享一张生活图/梗图，不配追问。\n2. 用共同话题重启：提到之前${profile.interests.ifBlank { "聊过的兴趣" }}的新进展。\n3. 体面收尾：两次无回应则停止追加。"
    }

    fun momentAdvice(draft: String, profile: ProfileEntity): String {
        val suitable = if (draft.trim().length > 3) "适合发" else "信息偏少，建议补充具体场景"
        return "适合度：$suitable\n配文建议：轻描述+留一点可接话钩子。\n时机：晚上 20:00-22:30 更自然；当前阶段${profile.relationStage}，避免过度暗示。"
    }

    fun photoReply(desc: String, profile: ProfileEntity): String {
        val scene = desc.ifBlank { "这个场景" }
        return "回复建议：先具体夸细节，再轻提问。\n话术示例：这张光线挺舒服的，是在$scene拍的吗？\n自己出图：干净自然、有生活场景、能引出共同话题。\n当前类型：${profile.typeTag}，风险${profile.riskLevel}。"
    }

    fun photoScore(desc: String): PhotoScoreResult {
        val text = desc.trim()
        val clarity = if (text.contains("清晰") || text.contains("光线")) 82 else 70
        val natural = if (text.contains("自然") || text.contains("生活")) 85 else 72
        val topic = if (text.contains("咖啡") || text.contains("旅行") || text.contains("宠物")) 84 else 68
        val clean = if (text.contains("干净") || text.contains("简洁")) 80 else 70
        val dims = mapOf("清晰度" to clarity, "自然感" to natural, "话题性" to topic, "干净度" to clean)
        val avg = dims.values.average().toInt()
        return PhotoScoreResult(dims, "综合约 $avg 分。保留生活场景感，减少过度滤镜；可配一句轻描述。")
    }

    fun profileOptimization(profile: ProfileEntity): String {
        val tips = mutableListOf<String>()
        if (profile.basicInfo.isBlank()) tips.add("补充基础信息：年龄段/城市/职业方向。")
        if (profile.interests.isBlank()) tips.add("补充 2-3 个具体兴趣。")
        if (profile.speakingStyle.isBlank()) tips.add("记录对方说话风格。")
        if (profile.riskLevel != "低") tips.add("高风险对象不要补隐私信息。")
        if (tips.isEmpty()) tips.add("资料卡已较完整。")
        return tips.joinToString("\n")
    }

    fun datePlan(profile: ProfileEntity): String {
        if (profile.riskLevel == "高" || profile.typeTag == "疑似话术利益型") {
            return "高风险对象不生成线下推进。先核验身份与真实意愿。"
        }
        val it = profile.interests.ifBlank { "咖啡/散步" }
        return "线下点子：围绕“$it”选低压力公共场所，时间 60-90 分钟。\n邀约话术：这话题线下聊应该更有意思，哪天有空一起喝杯咖啡？不方便也没关系。\n注意：给明确退路，不涉及费用诱导。"
    }

    fun coWatch(content: String, profile: ProfileEntity): String {
        return "共同观看关联分析：\n内容关键词：${content.ifBlank { "未输入" }}\n可关联兴趣：${profile.interests.ifBlank { "待补充" }}\n建议话术：这个片段让我想到你之前说的${profile.interests.ifBlank { "那个话题" }}，你觉得像吗？\n边界：只做轻分享。"
    }

    fun longTermPattern(logs: List<BehaviorLogEntity>): String {
        if (logs.isEmpty()) return "暂无长期行为记录，先完成几次“结束并更新资料”。"
        val riskCount = logs.count { it.riskLevel != "低" }
        val avg = logs.map { it.score }.average().toInt()
        val stages = logs.groupingBy { it.stage }.eachCount().entries.joinToString("、") { "${it.key}:${it.value}" }
        val trend = if (logs.size >= 2 && logs.first().score > logs.last().score) "近期氛围下降" else "近期氛围平稳或上升"
        return "长期模式：记录${logs.size}次，平均氛围$avg，风险出现$riskCount次，阶段分布$stages，$trend。\n提醒：若风险多次出现，停止利益追加并降低投入。"
    }

    fun mixedSignalAdvice(text: String): String {
        val hasJealous = Regex("吃醋|别人|竞争|暧昧|朋友|约").containsMatchIn(text)
        return if (hasJealous) {
            "低压力回应：我理解你会有这种感觉，不过我不想猜。你更希望我怎么处理？\n边界选项：1. 直接说感受；2. 约定不试探；3. 先降频观察。"
        } else {
            "未识别到明显吃醋/竞争信号。可用：你刚才那句我有点没接住，你真实想法是什么？"
        }
    }

    fun practiceReply(profile: ProfileEntity, userText: String): String {
        val risky = profile.riskLevel == "高" || profile.typeTag == "疑似话术利益型"
        return when {
            risky && moneyRegex.containsMatchIn(userText) ->
                "（模拟）可以呀，先表示一下诚意呗，帮我冲个榜/转个红包再说～【风险提示：典型利益诱导，建议停止追加】"
            risky -> "（模拟）最近有点忙，你有空可以来我直播间/厅里坐坐呀。【提示：仍在把关系往利益场景引】"
            profile.typeTag == "主播或语音厅从业者" -> "（模拟）谢谢支持呀，不过私下我一般聊得比较少，看时间吧～"
            profile.relationStage == "暧昧升温" -> "（模拟）哈哈你这么说我有点不知道怎么接了，不过还挺开心的。"
            else -> "（模拟）嗯嗯，听起来还挺有意思的，然后呢？"
        }
    }
}

object AiClient {
    private val client = OkHttpClient()

    suspend fun analyze(
        settings: AiSettings,
        profile: ProfileEntity,
        chat: String,
        mood: String,
        tone: String,
        styleSamples: List<String>
    ): Advice? = withContext(Dispatchers.IO) {
        if (settings.endpoint.isBlank() || settings.apiKey.isBlank()) return@withContext null
        val system = """
你是社交沟通复盘与边界提醒助手。只输出合法 JSON。
规则：
1. 严格基于当前对象资料卡，不混用其他对象信息。
2. 高风险/利益话术只做风险提示，不协助欺骗、操控、诱导转账或露骨内容。
3. 暧昧/亲密推进遵守双方自愿、尊重边界、非露骨、可随时停止，必须包含边界确认话术。
4. 输出 JSON schema：
{
  "typeTag": "待观察|普通人|主播或语音厅从业者|疑似话术利益型",
  "riskLevel": "低|中|高",
  "relationStage": "阶段",
  "strategy": "策略",
  "atmosphereScore": 60,
  "interestReason": "原因",
  "tensionTiming": "时机与理由",
  "typeBasis": ["判断依据"],
  "suggestions": [{"tone":"自然|幽默|稳重|暧昧克制|边界确认","text":"可发送话术","reason":"为什么有效/注意点"}],
  "review": {"pros":["优点"],"cons":["缺点"],"advice":"改进建议"},
  "openers": ["开场白1","开场白2","开场白3"],
  "reactivation": "沉默激活策略",
  "momentAdvice": "朋友圈建议",
  "photoAdvice": "照片回复建议"
}
        """.trimIndent()

        val profileJson = JSONObject().apply {
            put("displayName", profile.displayName)
            put("basicInfo", profile.basicInfo)
            put("interests", profile.interests)
            put("personality", profile.personality)
            put("speakingStyle", profile.speakingStyle)
            put("relationStage", profile.relationStage)
            put("relationDesc", profile.relationDesc)
            put("keyMilestones", profile.keyMilestones)
            put("typeTag", profile.typeTag)
            put("riskLevel", profile.riskLevel)
            put("strategy", profile.strategy)
            put("atmosphereScore", profile.atmosphereScore)
        }.toString()

        val user = "资料卡:$profileJson\n用户情绪:$mood\n语气偏好:$tone\n当前聊天:$chat\n历史风格样本:${styleSamples.joinToString(" | ")}"
        val body = JSONObject().apply {
            put("model", settings.model.ifBlank { "gpt-4o-mini" })
            put("temperature", 0.6)
            put("response_format", JSONObject().put("type", "json_object"))
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", system))
                put(JSONObject().put("role", "user").put("content", user))
            })
        }
        val req = Request.Builder()
            .url(settings.endpoint)
            .header("Authorization", "Bearer ${settings.apiKey}")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val raw = resp.body?.string() ?: return@withContext null
                val root = JSONObject(raw)
                val content = root.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content") ?: return@withContext null
                parseAdvice(content)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseAdvice(content: String): Advice? {
        return try {
            val o = JSONObject(content)
            val suggestions = mutableListOf<Suggestion>()
            val arr = o.optJSONArray("suggestions") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val s = arr.optJSONObject(i) ?: continue
                suggestions.add(Suggestion(s.optString("tone", "自然"), s.optString("text", ""), s.optString("reason", "")))
            }
            if (suggestions.size < 3) return null
            val basis = mutableListOf<String>()
            val bArr = o.optJSONArray("typeBasis") ?: JSONArray()
            for (i in 0 until bArr.length()) basis.add(bArr.optString(i))
            val reviewObj = o.optJSONObject("review")
            val review = if (reviewObj != null) {
                val pros = mutableListOf<String>()
                val cons = mutableListOf<String>()
                val pArr = reviewObj.optJSONArray("pros") ?: JSONArray()
                val cArr = reviewObj.optJSONArray("cons") ?: JSONArray()
                for (i in 0 until pArr.length()) pros.add(pArr.optString(i))
                for (i in 0 until cArr.length()) cons.add(cArr.optString(i))
                ReviewResult(pros, cons, reviewObj.optString("advice", ""))
            } else null
            val openers = mutableListOf<String>()
            val oArr = o.optJSONArray("openers") ?: JSONArray()
            for (i in 0 until oArr.length()) openers.add(oArr.optString(i))
            Advice(
                typeTag = o.optString("typeTag", "待观察"),
                riskLevel = o.optString("riskLevel", "低"),
                relationStage = o.optString("relationStage", "初识"),
                strategy = o.optString("strategy", ""),
                atmosphereScore = o.optInt("atmosphereScore", 60),
                interestReason = o.optString("interestReason", ""),
                tensionTiming = o.optString("tensionTiming", ""),
                typeBasis = basis,
                suggestions = suggestions,
                review = review,
                openers = openers,
                reactivation = o.optString("reactivation", ""),
                momentAdvice = o.optString("momentAdvice", ""),
                photoAdvice = o.optString("photoAdvice", "")
            )
        } catch (_: Exception) {
            null
        }
    }
}

object SyncClient {
    private val client = OkHttpClient()

    suspend fun push(endpoint: String, json: String): Boolean = withContext(Dispatchers.IO) {
        if (endpoint.isBlank()) return@withContext false
        val req = Request.Builder().url(endpoint).post(json.toRequestBody("application/json".toMediaType())).build()
        try {
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun pull(endpoint: String): String? = withContext(Dispatchers.IO) {
        if (endpoint.isBlank()) return@withContext null
        val req = Request.Builder().url(endpoint).get().build()
        try {
            client.newCall(req).execute().use { resp -> if (!resp.isSuccessful) null else resp.body?.string() }
        } catch (_: Exception) {
            null
        }
    }
}

object FeatureConfig {
    val DEFAULT_FLAGS = listOf(
        "p0_overlay", "p0_read_screen", "p0_profile_isolate", "p0_advice",
        "p1_review", "p1_tools", "p2_growth", "p2_dashboard",
        "p3_voice", "p3_ime", "p3_sync"
    )
    private val client = OkHttpClient()

    suspend fun fetch(url: String): Map<String, Boolean> = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext emptyMap()
        val req = Request.Builder().url(url).get().build()
        try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyMap()
                val raw = resp.body?.string() ?: return@withContext emptyMap()
                val flags = JSONObject(raw).optJSONObject("flags") ?: return@withContext emptyMap()
                val out = mutableMapOf<String, Boolean>()
                val keys = flags.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    out[k] = flags.optBoolean(k, false)
                }
                out
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }
}

object VoiceHelper {
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null

    fun startListening(context: Context, onResult: (String) -> Unit, onError: (String) -> Unit) {
        try {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) { onError("语音识别不可用或未授权，错误码：$error") }
                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (text.isBlank()) onError("未识别到文本") else onResult(text)
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            }
            recognizer?.startListening(intent)
        } catch (_: Exception) {
            onError("语音识别不可用，请改用文本输入")
        }
    }

    fun speak(context: Context, text: String) {
        if (text.isBlank()) return
        try {
            if (tts == null) {
                tts = TextToSpeech(context) { status ->
                    if (status == TextToSpeech.SUCCESS) tts?.language = Locale.CHINA
                }
            }
            tts?.language = Locale.CHINA
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "relation_coach")
        } catch (_: Exception) {
        }
    }
}

class ChatAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() { instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    fun captureVisibleText(): String {
        val root = rootInActiveWindow ?: return ""
        val sb = StringBuilder()
        fun walk(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 12) return
            if (!node.text.isNullOrBlank()) sb.append(node.text).append("\n")
            for (i in 0 until node.childCount) walk(node.getChild(i), depth + 1)
        }
        walk(root, 0)
        return sb.toString().trim()
    }

    companion object {
        @Volatile var instance: ChatAccessibilityService? = null
    }
}

object SuggestionBus {
    @Volatile var suggestion: String = ""
}

class CoachImeService : InputMethodService() {
    private var suggestionText: AndroidTextView? = null

    override fun onCreateInputView(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }
        val title = AndroidTextView(this).apply { text = "关系助手键盘（手动插入，不自动发送）"; textSize = 14f }
        suggestionText = AndroidTextView(this).apply {
            text = SuggestionBus.suggestion.ifBlank { "暂无建议，请在 App 建议卡片点击“复制/填入键盘”" }
            textSize = 16f
            setPadding(0, 12, 0, 12)
        }
        val insertBtn = AndroidButton(this).apply {
            text = "插入建议到输入框"
            setOnClickListener { if (SuggestionBus.suggestion.isNotBlank()) currentInputConnection?.commitText(SuggestionBus.suggestion, 1) }
        }
        val clearBtn = AndroidButton(this).apply {
            text = "清空建议"
            setOnClickListener { SuggestionBus.suggestion = ""; suggestionText?.text = "暂无建议" }
        }
        box.addView(title)
        box.addView(suggestionText)
        box.addView(insertBtn)
        box.addView(clearBtn)
        return box
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        suggestionText?.text = SuggestionBus.suggestion.ifBlank { "暂无建议，请在 App 建议卡片点击“复制/填入键盘”" }
    }
}

class FloatingBallService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var ball: View
    private var panel: View? = null
    private var lastSuggestion: String = ""
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForegroundSafe()
        showBall()
    }

    private fun startForegroundSafe() {
        val channelId = "floating_coach"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(NotificationChannel(channelId, "悬浮助手", NotificationManager.IMPORTANCE_LOW))
        }
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("关系沟通助手运行中")
            .setContentText("拖动悬浮球，点击展开面板")
            .build()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, 1001, notification, type)
    }

    private fun overlayParams(w: Int, h: Int): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            w, h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
    }

    private fun showBall() {
        val params = overlayParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT)
        val btn = AndroidButton(this).apply {
            text = "AI"
            alpha = 0.9f
            setOnClickListener { togglePanel() }
            setOnTouchListener(object : View.OnTouchListener {
                var lx = 0; var ly = 0; var dx = 0; var dy = 0
                override fun onTouch(v: View, e: MotionEvent): Boolean {
                    when (e.action) {
                        MotionEvent.ACTION_DOWN -> { lx = params.x; ly = params.y; dx = e.rawX.toInt(); dy = e.rawY.toInt() }
                        MotionEvent.ACTION_MOVE -> { params.x = lx + (e.rawX.toInt() - dx); params.y = ly + (e.rawY.toInt() - dy); wm.updateViewLayout(v, params) }
                    }
                    return false
                }
            })
        }
        ball = btn
        try { wm.addView(ball, params) } catch (_: Exception) { stopSelf() }
    }

    private fun togglePanel() {
        if (panel != null) { wm.removeView(panel); panel = null; return }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(24, 28, 36))
            setPadding(28, 28, 28, 28)
        }
        val status = AndroidTextView(this).apply { setTextColor(Color.WHITE); textSize = 13f; text = "当前对象读取中..." }
        val out = AndroidTextView(this).apply { setTextColor(Color.rgb(180, 210, 255)); textSize = 13f; setPadding(0, 12, 0, 12) }
        val readBtn = AndroidButton(this).apply {
            text = "读取屏幕/剪贴板并生成"
            setOnClickListener {
                scope.launch {
                    val app = application as CoachApp
                    val dao = app.db.dao()
                    val currentId = SettingsStore.currentContactId(this@FloatingBallService)
                    val profile = (currentId?.let { dao.getProfile(it) }) ?: dao.getAllProfiles().firstOrNull()
                    if (profile == null) { status.text = "无资料卡，请先在 App 新建对象"; return@launch }
                    val screen = ChatAccessibilityService.instance?.captureVisibleText().orEmpty()
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(this@FloatingBallService)?.toString().orEmpty()
                    val input = screen.ifBlank { clip }
                    val adv = Engine.analyze(profile, input, "平稳", "自然")
                    lastSuggestion = adv.suggestions.firstOrNull()?.text.orEmpty()
                    SuggestionBus.suggestion = lastSuggestion
                    status.text = "对象:${profile.displayName} | ${adv.typeTag} | 风险:${adv.riskLevel} | 氛围:${adv.atmosphereScore}"
                    out.text = "策略：${adv.strategy}\n张力时机：${adv.tensionTiming}\n\n" + adv.suggestions.joinToString("\n\n") { "【${it.tone}】${it.text}\n原因：${it.reason}" }
                }
            }
        }
        val copyBtn = AndroidButton(this).apply {
            text = "复制首选并填入键盘"
            setOnClickListener {
                if (lastSuggestion.isNotBlank()) {
                    SuggestionBus.suggestion = lastSuggestion
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("suggestion", lastSuggestion))
                    out.text = "已复制并送入键盘面板：$lastSuggestion"
                }
            }
        }
        val closeBtn = AndroidButton(this).apply { text = "收起"; setOnClickListener { togglePanel() } }
        box.addView(status)
        box.addView(readBtn)
        box.addView(copyBtn)
        box.addView(ScrollView(this).apply { addView(out) })
        box.addView(closeBtn)
        val params = overlayParams(760, WindowManager.LayoutParams.WRAP_CONTENT).apply { gravity = Gravity.CENTER }
        panel = box
        try { wm.addView(box, params) } catch (_: Exception) { }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        runCatching { wm.removeView(ball) }
        panel?.let { runCatching { wm.removeView(it) } }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = (app as CoachApp).db.dao()

    val profiles = MutableStateFlow<List<ProfileEntity>>(emptyList())
    val currentProfile = MutableStateFlow<ProfileEntity?>(null)
    val advice = MutableStateFlow<Advice?>(null)
    val review = MutableStateFlow<ReviewResult?>(null)
    val practice = MutableStateFlow<List<PracticeEntity>>(emptyList())
    val reviews = MutableStateFlow<List<ReviewEntity>>(emptyList())
    val redFlags = MutableStateFlow<List<RedFlagEntity>>(emptyList())
    val behaviorLogs = MutableStateFlow<List<BehaviorLogEntity>>(emptyList())
    val styleSamples = MutableStateFlow<List<StyleSampleEntity>>(emptyList())
    val checkIns = MutableStateFlow<List<CheckInEntity>>(emptyList())
    val featureFlags = MutableStateFlow<List<FeatureFlagEntity>>(emptyList())
    val exportJson = MutableStateFlow("")
    val syncStatus = MutableStateFlow("")

    init {
        viewModelScope.launch {
            ensureDefault()
            ensureFlags()
            refreshAllSuspend()
        }
    }

    private suspend fun ensureDefault() {
        if (dao.getAllProfiles().isEmpty()) {
            dao.upsertProfile(ProfileEntity("default", "默认对象"))
            SettingsStore.setCurrentContactId(getApplication(), "default")
        }
    }

    private suspend fun ensureFlags() {
        FeatureConfig.DEFAULT_FLAGS.forEach { key ->
            if (dao.getFlag(key) == null) dao.upsertFlag(FeatureFlagEntity(key, true, false))
        }
    }

    private suspend fun currentId(): String {
        val saved = SettingsStore.currentContactId(getApplication())
        val list = dao.getAllProfiles()
        val id = saved?.takeIf { s -> list.any { it.contactId == s } } ?: list.firstOrNull()?.contactId ?: "default"
        SettingsStore.setCurrentContactId(getApplication(), id)
        return id
    }

    fun refreshAll() { viewModelScope.launch { refreshAllSuspend() } }

    private suspend fun refreshAllSuspend() {
        profiles.value = dao.getAllProfiles()
        val id = currentId()
        currentProfile.value = dao.getProfile(id)
        practice.value = dao.getPractice(id)
        reviews.value = dao.getReviews(id)
        redFlags.value = dao.getRedFlags(id)
        behaviorLogs.value = dao.getBehaviorLogs(id)
        styleSamples.value = dao.getStyleSamples(id)
        checkIns.value = dao.getCheckIns(id)
        featureFlags.value = dao.getAllFlags()
    }

    fun selectContact(id: String) {
        SettingsStore.setCurrentContactId(getApplication(), id)
        advice.value = null
        review.value = null
        refreshAll()
    }

    fun createContact(name: String) {
        val safeName = name.trim()
        if (safeName.isBlank()) return
        viewModelScope.launch {
            val id = "c_" + System.currentTimeMillis()
            dao.upsertProfile(ProfileEntity(id, safeName))
            SettingsStore.setCurrentContactId(getApplication(), id)
            refreshAllSuspend()
        }
    }

    fun saveProfile(profile: ProfileEntity) {
        viewModelScope.launch {
            dao.upsertProfile(profile.copy(updatedAt = System.currentTimeMillis()))
            refreshAllSuspend()
        }
    }

    fun deleteCurrentContact() {
        val id = currentProfile.value?.contactId ?: return
        viewModelScope.launch {
            dao.deleteContactCascade(id)
            val rest = dao.getAllProfiles()
            if (rest.isEmpty()) {
                dao.upsertProfile(ProfileEntity("default", "默认对象"))
                SettingsStore.setCurrentContactId(getApplication(), "default")
            } else {
                SettingsStore.setCurrentContactId(getApplication(), rest.first().contactId)
            }
            refreshAllSuspend()
        }
    }

    fun generateAdvice(chat: String, mood: String, tone: String) {
        val p = currentProfile.value ?: return
        viewModelScope.launch {
            val settings = SettingsStore.load(getApplication())
            val samples = styleSamples.value.map { it.text }
            val ai = AiClient.analyze(settings, p, chat, mood, tone, samples)
            val result = if (ai != null && ai.suggestions.size >= 3) ai else Engine.analyze(p, chat, mood, tone)
            advice.value = result
            SuggestionBus.suggestion = result.suggestions.firstOrNull()?.text.orEmpty()
        }
    }

    fun endChatUpdate(chat: String, mood: String, tone: String) {
        val p = currentProfile.value ?: return
        viewModelScope.launch {
            val res = advice.value ?: Engine.analyze(p, chat, mood, tone)
            val now = System.currentTimeMillis()
            val time = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(now))
            val milestone = "[$time] 阶段:${res.relationStage} 氛围:${res.atmosphereScore} 风险:${res.riskLevel}"
            val updated = p.copy(
                typeTag = res.typeTag,
                riskLevel = res.riskLevel,
                relationStage = res.relationStage,
                strategy = res.strategy,
                atmosphereScore = res.atmosphereScore,
                keyMilestones = if (p.keyMilestones.isBlank()) milestone else p.keyMilestones + "\n" + milestone,
                updatedAt = now
            )
            dao.upsertProfile(updated)
            dao.insertBehaviorLog(BehaviorLogEntity(contactId = p.contactId, typeTag = res.typeTag, riskLevel = res.riskLevel, stage = res.relationStage, score = res.atmosphereScore, timestamp = now))
            if (res.riskLevel != "低" || res.typeTag == "疑似话术利益型") {
                dao.insertRedFlag(RedFlagEntity(contactId = p.contactId, signal = res.typeBasis.joinToString("；").ifBlank { "风险信号" }, riskLevel = res.riskLevel, timestamp = now))
            }
            refreshAllSuspend()
        }
    }

    fun generateReview(chat: String, mood: String, tone: String) {
        val p = currentProfile.value ?: return
        viewModelScope.launch {
            val r = Engine.buildReview(chat, mood, tone, p)
            review.value = r
            dao.insertReview(ReviewEntity(contactId = p.contactId, pros = r.pros.joinToString("；"), cons = r.cons.joinToString("；"), advice = r.advice))
            refreshAllSuspend()
        }
    }

    fun practiceSend(text: String) {
        val p = currentProfile.value ?: return
        val content = text.trim()
        if (content.isBlank()) return
        viewModelScope.launch {
            dao.insertPractice(PracticeEntity(contactId = p.contactId, role = "me", text = content))
            val reply = Engine.practiceReply(p, content)
            dao.insertPractice(PracticeEntity(contactId = p.contactId, role = "ta", text = reply))
            refreshAllSuspend()
        }
    }

    fun addStyleSample(text: String) {
        val p = currentProfile.value ?: return
        val t = text.trim()
        if (t.isBlank()) return
        viewModelScope.launch {
            dao.insertStyleSample(StyleSampleEntity(contactId = p.contactId, text = t))
            refreshAllSuspend()
        }
    }

    fun clearStyleSamples() {
        val p = currentProfile.value ?: return
        viewModelScope.launch {
            dao.deleteStyleSamples(p.contactId)
            refreshAllSuspend()
        }
    }

    fun checkIn() {
        val p = currentProfile.value ?: return
        viewModelScope.launch {
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date())
            dao.insertCheckIn(CheckInEntity(contactId = p.contactId, date = date))
            refreshAllSuspend()
        }
    }

    fun exportAll() {
        viewModelScope.launch {
            exportJson.value = buildExportJson()
        }
    }

    private suspend fun buildExportJson(): String {
        val root = JSONObject()
        val profilesArr = JSONArray()
        dao.getAllProfiles().forEach { p ->
            profilesArr.put(JSONObject().apply {
                put("contactId", p.contactId); put("displayName", p.displayName)
                put("basicInfo", p.basicInfo); put("interests", p.interests)
                put("personality", p.personality); put("speakingStyle", p.speakingStyle)
                put("relationStage", p.relationStage); put("relationDesc", p.relationDesc)
                put("keyMilestones", p.keyMilestones); put("typeTag", p.typeTag)
                put("riskLevel", p.riskLevel); put("strategy", p.strategy)
                put("atmosphereScore", p.atmosphereScore); put("updatedAt", p.updatedAt)
                put("typeOverridden", p.typeOverridden)
            })
        }
        root.put("profiles", profilesArr)
        val practiceArr = JSONArray()
        dao.getAllPractices().forEach { x ->
            practiceArr.put(JSONObject().apply { put("contactId", x.contactId); put("role", x.role); put("text", x.text); put("timestamp", x.timestamp) })
        }
        root.put("practice", practiceArr)
        val reviewsArr = JSONArray()
        dao.getAllReviews().forEach { x ->
            reviewsArr.put(JSONObject().apply { put("contactId", x.contactId); put("pros", x.pros); put("cons", x.cons); put("advice", x.advice); put("timestamp", x.timestamp) })
        }
        root.put("reviews", reviewsArr)
        val redArr = JSONArray()
        dao.getAllRedFlags().forEach { x ->
            redArr.put(JSONObject().apply { put("contactId", x.contactId); put("signal", x.signal); put("riskLevel", x.riskLevel); put("timestamp", x.timestamp) })
        }
        root.put("redFlags", redArr)
        val styleArr = JSONArray()
        dao.getAllStyleSamples().forEach { x ->
            styleArr.put(JSONObject().apply { put("contactId", x.contactId); put("text", x.text); put("timestamp", x.timestamp) })
        }
        root.put("styleSamples", styleArr)
        val behaviorArr = JSONArray()
        dao.getAllBehaviorLogs().forEach { x ->
            behaviorArr.put(JSONObject().apply { put("contactId", x.contactId); put("typeTag", x.typeTag); put("riskLevel", x.riskLevel); put("stage", x.stage); put("score", x.score); put("timestamp", x.timestamp) })
        }
        root.put("behaviorLogs", behaviorArr)
        val checkArr = JSONArray()
        dao.getAllCheckIns().forEach { x ->
            checkArr.put(JSONObject().apply { put("contactId", x.contactId); put("date", x.date); put("timestamp", x.timestamp) })
        }
        root.put("checkIns", checkArr)
        return root.toString(2)
    }

    fun importJson(json: String) {
        viewModelScope.launch {
            try {
                importJsonSuspend(json)
                syncStatus.value = "导入成功"
            } catch (e: Exception) {
                syncStatus.value = "导入失败：${e.message}"
            }
        }
    }

    private suspend fun importJsonSuspend(json: String) {
        val root = JSONObject(json)
        dao.clearAllData()
        val profilesArr = root.optJSONArray("profiles") ?: JSONArray()
        for (i in 0 until profilesArr.length()) {
            val o = profilesArr.optJSONObject(i) ?: continue
            dao.upsertProfile(ProfileEntity(
                contactId = o.optString("contactId", "default"),
                displayName = o.optString("displayName", "未命名"),
                basicInfo = o.optString("basicInfo", ""),
                interests = o.optString("interests", ""),
                personality = o.optString("personality", ""),
                speakingStyle = o.optString("speakingStyle", ""),
                relationStage = o.optString("relationStage", "初识"),
                relationDesc = o.optString("relationDesc", ""),
                keyMilestones = o.optString("keyMilestones", ""),
                typeTag = o.optString("typeTag", "待观察"),
                riskLevel = o.optString("riskLevel", "低"),
                strategy = o.optString("strategy", ""),
                atmosphereScore = o.optInt("atmosphereScore", 60),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                typeOverridden = o.optBoolean("typeOverridden", false)
            ))
        }
        val practiceArr = root.optJSONArray("practice") ?: JSONArray()
        for (i in 0 until practiceArr.length()) {
            val o = practiceArr.optJSONObject(i) ?: continue
            dao.insertPractice(PracticeEntity(contactId = o.optString("contactId", "default"), role = o.optString("role", "me"), text = o.optString("text", ""), timestamp = o.optLong("timestamp", System.currentTimeMillis())))
        }
        val reviewsArr = root.optJSONArray("reviews") ?: JSONArray()
        for (i in 0 until reviewsArr.length()) {
            val o = reviewsArr.optJSONObject(i) ?: continue
            dao.insertReview(ReviewEntity(contactId = o.optString("contactId", "default"), pros = o.optString("pros", ""), cons = o.optString("cons", ""), advice = o.optString("advice", ""), timestamp = o.optLong("timestamp", System.currentTimeMillis())))
        }
        val redArr = root.optJSONArray("redFlags") ?: JSONArray()
        for (i in 0 until redArr.length()) {
            val o = redArr.optJSONObject(i) ?: continue
            dao.insertRedFlag(RedFlagEntity(contactId = o.optString("contactId", "default"), signal = o.optString("signal", ""), riskLevel = o.optString("riskLevel", "低"), timestamp = o.optLong("timestamp", System.currentTimeMillis())))
        }
        val styleArr = root.optJSONArray("styleSamples") ?: JSONArray()
        for (i in 0 until styleArr.length()) {
            val o = styleArr.optJSONObject(i) ?: continue
            dao.insertStyleSample(StyleSampleEntity(contactId = o.optString("contactId", "default"), text = o.optString("text", ""), timestamp = o.optLong("timestamp", System.currentTimeMillis())))
        }
        val behaviorArr = root.optJSONArray("behaviorLogs") ?: JSONArray()
        for (i in 0 until behaviorArr.length()) {
            val o = behaviorArr.optJSONObject(i) ?: continue
            dao.insertBehaviorLog(BehaviorLogEntity(contactId = o.optString("contactId", "default"), typeTag = o.optString("typeTag", "待观察"), riskLevel = o.optString("riskLevel", "低"), stage = o.optString("stage", "初识"), score = o.optInt("score", 60), timestamp = o.optLong("timestamp", System.currentTimeMillis())))
        }
        val checkArr = root.optJSONArray("checkIns") ?: JSONArray()
        for (i in 0 until checkArr.length()) {
            val o = checkArr.optJSONObject(i) ?: continue
            dao.insertCheckIn(CheckInEntity(contactId = o.optString("contactId", "default"), date = o.optString("date", ""), timestamp = o.optLong("timestamp", System.currentTimeMillis())))
        }
        ensureDefault()
        ensureFlags()
        refreshAllSuspend()
    }

    fun pushSync() {
        viewModelScope.launch {
            val endpoint = SettingsStore.load(getApplication()).syncEndpoint
            if (endpoint.isBlank()) { syncStatus.value = "请先填写同步 endpoint"; return@launch }
            syncStatus.value = if (SyncClient.push(endpoint, buildExportJson())) "同步上传成功" else "同步上传失败"
        }
    }

    fun pullSync() {
        viewModelScope.launch {
            val endpoint = SettingsStore.load(getApplication()).syncEndpoint
            if (endpoint.isBlank()) { syncStatus.value = "请先填写同步 endpoint"; return@launch }
            val json = SyncClient.pull(endpoint)
            if (json.isNullOrBlank()) syncStatus.value = "同步拉取失败" else {
                try {
                    importJsonSuspend(json)
                    syncStatus.value = "同步拉取并导入成功"
                } catch (e: Exception) {
                    syncStatus.value = "同步解析失败：${e.message}"
                }
            }
        }
    }

    fun fetchRemoteFlags() {
        viewModelScope.launch {
            val url = SettingsStore.load(getApplication()).remoteConfigUrl
            if (url.isBlank()) { syncStatus.value = "请先填写远程配置 URL"; return@launch }
            val remote = FeatureConfig.fetch(url)
            if (remote.isEmpty()) syncStatus.value = "远程配置为空或拉取失败" else {
                remote.forEach { (k, v) ->
                    val old = dao.getFlag(k)
                    dao.upsertFlag(FeatureFlagEntity(k, v, old?.localOverride ?: false))
                }
                syncStatus.value = "远程配置已更新 ${remote.size} 项"
                refreshAllSuspend()
            }
        }
    }

    fun toggleFlag(key: String, enabled: Boolean) {
        viewModelScope.launch {
            dao.upsertFlag(FeatureFlagEntity(key, enabled, true))
            refreshAllSuspend()
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface {
                    val vm: AppViewModel = viewModel()
                    CoachRoot(vm)
                }
            }
        }
    }
}

@Composable
fun CoachRoot(vm: AppViewModel) {
    var tab by remember { mutableStateOf("chat") }
    Column(Modifier.fillMaxSize().padding(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val tabs = listOf("chat" to "对话", "profile" to "资料", "tools" to "工具", "practice" to "练习", "contacts" to "对象")
            tabs.forEach { (k, label) ->
                Button(onClick = { tab = k }, modifier = Modifier.weight(1f)) { Text(label, fontSize = 12.sp) }
            }
        }
        Spacer(Modifier.height(8.dp))
        when (tab) {
            "chat" -> ChatScreen(vm)
            "profile" -> ProfileScreen(vm)
            "tools" -> ToolsScreen(vm, onGoPractice = { tab = "practice" })
            "practice" -> PracticeScreen(vm)
            else -> ContactsScreen(vm)
        }
    }
}

@Composable
fun ChatScreen(vm: AppViewModel) {
    val current by vm.currentProfile.collectAsState()
    val advice by vm.advice.collectAsState()
    val context = LocalContext.current
    var chat by remember { mutableStateOf("") }
    var mood by remember { mutableStateOf("平稳") }
    var tone by remember { mutableStateOf("自然") }
    val profile = current
    if (profile == null) { Text("请先在对象页新建/选择对象"); return }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Card { Column(Modifier.padding(10.dp)) {
            Text("当前对象：${profile.displayName}")
            Text("类型:${profile.typeTag} 风险:${profile.riskLevel} 阶段:${profile.relationStage} 氛围:${profile.atmosphereScore}", fontSize = 12.sp)
        } }
        OutlinedTextField(chat, { chat = it }, label = { Text("当前聊天片段") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                chat = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
            }, modifier = Modifier.weight(1f)) { Text("读取剪贴板") }
            Button(onClick = { vm.generateAdvice(chat, mood, tone) }, modifier = Modifier.weight(1f)) { Text("生成建议") }
        }
        Text("情绪", fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("平稳", "紧张", "开心", "焦虑", "疲惫", "想推进", "想冷处理").forEach { m ->
                Button(onClick = { mood = m }, modifier = Modifier.weight(1f)) { Text(m, fontSize = 10.sp) }
            }
        }
        Text("语气", fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("自然", "幽默", "稳重", "暧昧克制").forEach { t ->
                Button(onClick = { tone = t }, modifier = Modifier.weight(1f)) { Text(t, fontSize = 10.sp) }
            }
        }
        Button(onClick = { vm.endChatUpdate(chat, mood, tone) }, modifier = Modifier.fillMaxWidth()) { Text("结束并更新资料卡与关系进度") }

        advice?.let { a ->
            Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("分析结果：${a.typeTag} 风险${a.riskLevel} 阶段${a.relationStage} 氛围${a.atmosphereScore}")
                Text("兴趣原因：${a.interestReason}", fontSize = 12.sp)
                Text("策略：${a.strategy}", fontSize = 12.sp)
                Text("张力时机：${a.tensionTiming}", fontSize = 12.sp)
                Text("判断依据：${a.typeBasis.joinToString("；")}", fontSize = 12.sp)
                a.suggestions.forEach { s ->
                    Card { Column(Modifier.padding(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("【${s.tone}】", modifier = Modifier.weight(1f), fontSize = 12.sp)
                            Button(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("s", s.text))
                                SuggestionBus.suggestion = s.text
                            }) { Text("复制", fontSize = 10.sp) }
                        }
                        Text(s.text)
                        Text("原因：${s.reason}", fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = { vm.addStyleSample(s.text) }) { Text("学习此风格") }
                            TextButton(onClick = { VoiceHelper.speak(context, s.text) }) { Text("朗读") }
                        }
                    } }
                }
            } }
        }
    }
}

@Composable
fun ProfileScreen(vm: AppViewModel) {
    val current by vm.currentProfile.collectAsState()
    val profile = current
    if (profile == null) { Text("请先在对象页新建/选择对象"); return }

    var name by remember(profile.contactId, profile.updatedAt) { mutableStateOf(profile.displayName) }
    var basic by remember(profile.contactId, profile.updatedAt) { mutableStateOf(profile.basicInfo) }
    var interests by remember(profile.contactId, profile.updatedAt) { mutableStateOf(profile.interests) }
    var personality by remember(profile.contactId, profile.updatedAt) { mutableStateOf(profile.personality) }
    var style by remember(profile.contactId, profile.updatedAt) { mutableStateOf(profile.speakingStyle) }
    var stage by remember(profile.contactId, profile.updatedAt) { mutableStateOf(profile.relationStage) }
    var desc by remember(profile.contactId, profile.updatedAt) { mutableStateOf(profile.relationDesc) }
    var milestones by remember(profile.contactId, profile.updatedAt) { mutableStateOf(profile.keyMilestones) }
    var typeTag by remember(profile.contactId, profile.updatedAt) { mutableStateOf(profile.typeTag) }
    var risk by remember(profile.contactId, profile.updatedAt) { mutableStateOf(profile.riskLevel) }
    var strategy by remember(profile.contactId, profile.updatedAt) { mutableStateOf(profile.strategy) }
    var manualOverride by remember(profile.contactId, profile.updatedAt) { mutableStateOf(profile.typeOverridden) }
    var optimization by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(name, { name = it }, label = { Text("对方名称/备注") }, modifier = Modifier.fillMaxWidth())
        Text("对象类型", fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("待观察", "普通人", "主播或语音厅从业者", "疑似话术利益型").forEach { t ->
                Button(onClick = { typeTag = t }, modifier = Modifier.weight(1f)) { Text(t, fontSize = 9.sp) }
            }
        }
        Text("风险等级", fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("低", "中", "高").forEach { r ->
                Button(onClick = { risk = r }, modifier = Modifier.weight(1f)) { Text(r) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("手动锁定类型（覆盖自动识别）", modifier = Modifier.weight(1f), fontSize = 12.sp)
            Switch(checked = manualOverride, onCheckedChange = { manualOverride = it })
        }
        OutlinedTextField(stage, { stage = it }, label = { Text("关系阶段") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(basic, { basic = it }, label = { Text("基础信息") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(interests, { interests = it }, label = { Text("兴趣爱好") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(personality, { personality = it }, label = { Text("性格") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(style, { style = it }, label = { Text("说话风格") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(desc, { desc = it }, label = { Text("关系阶段描述") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(milestones, { milestones = it }, label = { Text("关键节点") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(strategy, { strategy = it }, label = { Text("建议策略") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                vm.saveProfile(profile.copy(
                    displayName = name.trim().ifBlank { profile.displayName },
                    basicInfo = basic, interests = interests, personality = personality,
                    speakingStyle = style, relationStage = stage, relationDesc = desc,
                    keyMilestones = milestones, typeTag = typeTag, riskLevel = risk,
                    strategy = strategy, typeOverridden = manualOverride
                ))
            }, modifier = Modifier.weight(1f)) { Text("保存资料卡") }
            Button(onClick = { vm.deleteCurrentContact() }, modifier = Modifier.weight(1f)) { Text("删除该对象") }
        }
        Button(onClick = {
            optimization = Engine.profileOptimization(profile.copy(basicInfo = basic, interests = interests, personality = personality, speakingStyle = style, riskLevel = risk))
        }, modifier = Modifier.fillMaxWidth()) { Text("生成资料优化建议") }
        if (optimization.isNotBlank()) Card { Text(optimization, modifier = Modifier.padding(10.dp), fontSize = 13.sp) }
    }
}

@Composable
fun ToolsScreen(vm: AppViewModel, onGoPractice: () -> Unit) {
    val context = LocalContext.current
    val current by vm.currentProfile.collectAsState()
    val review by vm.review.collectAsState()
    val practice by vm.practice.collectAsState()
    val reviews by vm.reviews.collectAsState()
    val redFlags by vm.redFlags.collectAsState()
    val behaviorLogs by vm.behaviorLogs.collectAsState()
    val styleSamples by vm.styleSamples.collectAsState()
    val checkIns by vm.checkIns.collectAsState()
    val flags by vm.featureFlags.collectAsState()
    val exportJson by vm.exportJson.collectAsState()
    val syncStatus by vm.syncStatus.collectAsState()
    val profiles by vm.profiles.collectAsState()
    val profile = current
    if (profile == null) { Text("请先在对象页新建/选择对象"); return }

    var reviewChat by remember { mutableStateOf("") }
    var reviewMood by remember { mutableStateOf("平稳") }
    var reviewTone by remember { mutableStateOf("自然") }
    var openerOut by remember { mutableStateOf("") }
    var reactOut by remember { mutableStateOf("") }
    var momentDraft by remember { mutableStateOf("") }
    var momentOut by remember { mutableStateOf("") }
    var photoDesc by remember { mutableStateOf("") }
    var photoOut by remember { mutableStateOf("") }
    var scoreDesc by remember { mutableStateOf("") }
    var scoreOut by remember { mutableStateOf("") }
    var dateOut by remember { mutableStateOf("") }
    var watchInput by remember { mutableStateOf("") }
    var watchOut by remember { mutableStateOf("") }
    var patternOut by remember { mutableStateOf("") }
    var mixedInput by remember { mutableStateOf("") }
    var mixedOut by remember { mutableStateOf("") }
    var styleInput by remember { mutableStateOf("") }
    var importText by remember { mutableStateOf("") }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) VoiceHelper.startListening(context, onResult = { reviewChat = it }, onError = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() })
        else Toast.makeText(context, "未授权录音，请改用文本输入", Toast.LENGTH_SHORT).show()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("单次聊天复盘", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(reviewChat, { reviewChat = it }, label = { Text("复盘聊天片段") }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("平稳", "紧张", "开心", "焦虑", "疲惫", "想推进", "想冷处理").forEach { m ->
                    Button(onClick = { reviewMood = m }, modifier = Modifier.weight(1f)) { Text(m, fontSize = 9.sp) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("自然", "幽默", "稳重", "暧昧克制").forEach { t ->
                    Button(onClick = { reviewTone = t }, modifier = Modifier.weight(1f)) { Text(t, fontSize = 10.sp) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { vm.generateReview(reviewChat, reviewMood, reviewTone) }, modifier = Modifier.weight(1f)) { Text("生成复盘") }
                Button(onClick = { voiceLauncher.launch(Manifest.permission.RECORD_AUDIO) }, modifier = Modifier.weight(1f)) { Text("语音输入") }
            }
            review?.let {
                Text("优点：${it.pros.joinToString("；")}", fontSize = 13.sp)
                Text("缺点：${it.cons.joinToString("；")}", fontSize = 13.sp)
                Text("改进：${it.advice}", fontSize = 13.sp)
            }
        } }

        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("开场白 / 沉默激活", style = MaterialTheme.typography.titleMedium)
            Button(onClick = { openerOut = Engine.generateOpener(profile).joinToString("\n") }) { Text("生成开场白") }
            if (openerOut.isNotBlank()) Text(openerOut, fontSize = 13.sp)
            Button(onClick = { reactOut = Engine.reactivation(profile) }) { Text("沉默后重新激活策略") }
            if (reactOut.isNotBlank()) Text(reactOut, fontSize = 13.sp)
        } }

        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("朋友圈发布建议", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(momentDraft, { momentDraft = it }, label = { Text("文案/场景") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = { momentOut = Engine.momentAdvice(momentDraft, profile) }) { Text("生成朋友圈建议") }
            if (momentOut.isNotBlank()) Text(momentOut, fontSize = 13.sp)
        } }

        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("照片选择与回复建议", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(photoDesc, { photoDesc = it }, label = { Text("照片描述/对方来图描述") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = { photoOut = Engine.photoReply(photoDesc, profile) }) { Text("生成照片回复与出图建议") }
            if (photoOut.isNotBlank()) Text(photoOut, fontSize = 13.sp)
        } }

        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("照片评分与资料优化", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(scoreDesc, { scoreDesc = it }, label = { Text("照片描述") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = {
                val r = Engine.photoScore(scoreDesc)
                scoreOut = r.dimensions.entries.joinToString("；") { "${it.key}:${it.value}" } + "\n${r.advice}\n${r.disclaimer}"
            }) { Text("生成照片评分") }
            if (scoreOut.isNotBlank()) Text(scoreOut, fontSize = 13.sp)
        } }

        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("完整成长体系", style = MaterialTheme.typography.titleMedium)
            val ability = 60 + reviews.size * 2 + practice.size / 2
            Text("能力评分：$ability", fontSize = 16.sp)
            Text("复盘次数：${reviews.size} | 练习消息：${practice.size} | 打卡：${checkIns.size}", fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.checkIn() }, modifier = Modifier.weight(1f)) { Text("练习打卡") }
                Button(onClick = onGoPractice, modifier = Modifier.weight(1f)) { Text("弱项训练") }
            }
        } }

        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("约会点子与线下推进", style = MaterialTheme.typography.titleMedium)
            Button(onClick = { dateOut = Engine.datePlan(profile) }) { Text("生成约会策略") }
            if (dateOut.isNotBlank()) Text(dateOut, fontSize = 13.sp)
        } }

        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("共同观看模式深化", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(watchInput, { watchInput = it }, label = { Text("视频/图文内容描述") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = { watchOut = Engine.coWatch(watchInput, profile) }) { Text("生成关联分析") }
            if (watchOut.isNotBlank()) Text(watchOut, fontSize = 13.sp)
        } }

        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("长期行为模式识别", style = MaterialTheme.typography.titleMedium)
            Button(onClick = { patternOut = Engine.longTermPattern(behaviorLogs) }) { Text("分析长期模式") }
            if (patternOut.isNotBlank()) Text(patternOut, fontSize = 13.sp)
        } }

        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("红旗与沟通模式可视化", style = MaterialTheme.typography.titleMedium)
            if (redFlags.isEmpty()) Text("暂无红旗记录", fontSize = 13.sp)
            else redFlags.forEach { f -> Text("• ${f.riskLevel} | ${f.signal} | ${f.timestamp}", fontSize = 12.sp) }
        } }

        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("吃醋/竞争/混杂信号应对", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(mixedInput, { mixedInput = it }, label = { Text("输入对方相关话语") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = { mixedOut = Engine.mixedSignalAdvice(mixedInput) }) { Text("生成应对策略") }
            if (mixedOut.isNotBlank()) Text(mixedOut, fontSize = 13.sp)
        } }

        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("用户说话风格学习", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(styleInput, { styleInput = it }, label = { Text("保存一条你喜欢的表达") }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.addStyleSample(styleInput); styleInput = "" }, modifier = Modifier.weight(1f)) { Text("保存风格样本") }
                Button(onClick = { vm.clearStyleSamples() }, modifier = Modifier.weight(1f)) { Text("清空学习数据") }
            }
            Text("当前样本数：${styleSamples.size}", fontSize = 12.sp)
        } }

        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("数据导出 / 导入", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.exportAll() }, modifier = Modifier.weight(1f)) { Text("导出 JSON") }
                Button(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("export", exportJson))
                    val share = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, exportJson) }
                    context.startActivity(Intent.createChooser(share, "分享导出 JSON"))
                }, modifier = Modifier.weight(1f)) { Text("分享导出") }
            }
            OutlinedTextField(importText, { importText = it }, label = { Text("粘贴 JSON 导入") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = { vm.importJson(importText) }, modifier = Modifier.fillMaxWidth()) { Text("导入 JSON") }
            if (exportJson.isNotBlank()) Text("导出预览：${exportJson.take(120)}...", fontSize = 12.sp)
        } }

        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("多设备同步（BYOK）", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.pushSync() }, modifier = Modifier.weight(1f)) { Text("上传同步") }
                Button(onClick = { vm.pullSync() }, modifier = Modifier.weight(1f)) { Text("拉取同步") }
            }
            if (syncStatus.isNotBlank()) Text(syncStatus, fontSize = 12.sp)
        } }

        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("高级数据分析看板", style = MaterialTheme.typography.titleMedium)
            DashboardCharts(profiles, behaviorLogs)
        } }

        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("功能开关与远程配置", style = MaterialTheme.typography.titleMedium)
            Button(onClick = { vm.fetchRemoteFlags() }) { Text("拉取远程配置") }
            flags.forEach { f ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(f.flagKey, fontSize = 13.sp)
                        if (!f.enabled) Text("灰度中", fontSize = 11.sp, color = ComposeColor.Gray)
                    }
                    Switch(checked = f.enabled, onCheckedChange = { vm.toggleFlag(f.flagKey, it) })
                }
            }
        } }
    }
}

@Composable
fun DashboardCharts(profiles: List<ProfileEntity>, logs: List<BehaviorLogEntity>) {
    val stageCounts = profiles.groupingBy { it.relationStage }.eachCount()
    val maxCount = (stageCounts.values.maxOrNull() ?: 1).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("对象数量：${profiles.size}", fontSize = 12.sp)
        Text("阶段分布", fontSize = 12.sp)
        Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
            val keys = stageCounts.keys.take(5).toList()
            val barWidth = size.width / (keys.size * 2 + 1)
            keys.forEachIndexed { index, key ->
                val count = stageCounts[key] ?: 0
                val h = size.height * (count.toFloat() / maxCount.toFloat())
                drawRect(color = ComposeColor(0xFF5B8CFF), topLeft = Offset(barWidth * (index * 2 + 1), size.height - h), size = Size(barWidth, h))
            }
        }
        Text("氛围趋势（按记录）", fontSize = 12.sp)
        Canvas(modifier = Modifier.fillMaxWidth().height(100.dp)) {
            if (logs.size >= 2) {
                val sorted = logs.sortedBy { it.timestamp }
                val stepX = size.width / (sorted.size - 1)
                var prev = Offset(0f, size.height - size.height * (sorted[0].score / 100f))
                for (i in 1 until sorted.size) {
                    val cur = Offset(stepX * i, size.height - size.height * (sorted[i].score / 100f))
                    drawLine(ComposeColor(0xFF2ECC71), start = prev, end = cur, strokeWidth = 4f)
                    prev = cur
                }
            }
        }
    }
}

@Composable
fun PracticeScreen(vm: AppViewModel) {
    val current by vm.currentProfile.collectAsState()
    val practice by vm.practice.collectAsState()
    var input by remember { mutableStateOf("") }
    val profile = current
    if (profile == null) { Text("请先在对象页新建/选择对象"); return }
    Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("练习/模拟模式：${profile.displayName}", style = MaterialTheme.typography.titleMedium)
        Text("当前类型：${profile.typeTag} | 风险：${profile.riskLevel}", fontSize = 12.sp)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            practice.forEach { m ->
                Card { Text(if (m.role == "me") "我：${m.text}" else "对方：${m.text}", modifier = Modifier.padding(8.dp), fontSize = 13.sp) }
            }
        }
        OutlinedTextField(input, { input = it }, label = { Text("输入练习话术") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = { vm.practiceSend(input); input = "" }, modifier = Modifier.fillMaxWidth()) { Text("发送练习") }
    }
}

@Composable
fun ContactsScreen(vm: AppViewModel) {
    val profiles by vm.profiles.collectAsState()
    val current by vm.currentProfile.collectAsState()
    var newName by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        Toast.makeText(context, if (granted) "通知权限已授予" else "通知权限未授予", Toast.LENGTH_SHORT).show()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("权限引导与隐私控制", style = MaterialTheme.typography.titleMedium)
            Button(onClick = { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))) }, modifier = Modifier.fillMaxWidth()) { Text("1. 开启悬浮窗权限") }
            Button(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, modifier = Modifier.fillMaxWidth()) { Text("2. 开启无障碍读取服务") }
            Button(onClick = { if (Build.VERSION.SDK_INT >= 33) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else Toast.makeText(context, "当前系统无需通知权限", Toast.LENGTH_SHORT).show() }, modifier = Modifier.fillMaxWidth()) { Text("3. 申请通知权限") }
            Button(onClick = { context.startForegroundService(Intent(context, FloatingBallService::class.java)) }, modifier = Modifier.fillMaxWidth()) { Text("4. 启动悬浮球（前台保活）") }
            Button(onClick = { showSettings = true }, modifier = Modifier.fillMaxWidth()) { Text("AI 接口与同步设置") }
            Text("隐私说明：资料卡、练习、复盘、红旗记录均按对象 ID 本地隔离存储；删除对象会级联清除其关联数据；调用云端 AI 前需自行配置 API Key，不上传无关对象数据。", fontSize = 12.sp)
        } }

        Card { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("新建/切换对象（严格隔离）", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(newName, { newName = it }, label = { Text("对方名称/备注") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = { vm.createContact(newName); newName = "" }, modifier = Modifier.fillMaxWidth()) { Text("新建对象") }
        } }

        profiles.forEach { p ->
            Card { Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.displayName, style = MaterialTheme.typography.titleMedium)
                    Text("${p.typeTag} | 阶段:${p.relationStage} | 风险:${p.riskLevel}", fontSize = 12.sp)
                }
                if (current?.contactId == p.contactId) Text("当前", color = ComposeColor(0xFF5B8CFF), fontSize = 12.sp)
                else TextButton(onClick = { vm.selectContact(p.contactId) }) { Text("切换") }
            } }
        }
    }

    if (showSettings) SettingsDialog(onDismiss = { showSettings = false })
}

@Composable
fun SettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val loaded = remember { SettingsStore.load(context) }
    var endpoint by remember { mutableStateOf(loaded.endpoint) }
    var apiKey by remember { mutableStateOf(loaded.apiKey) }
    var model by remember { mutableStateOf(loaded.model) }
    var syncEndpoint by remember { mutableStateOf(loaded.syncEndpoint) }
    var remoteUrl by remember { mutableStateOf(loaded.remoteConfigUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("设置与隐私") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(endpoint, { endpoint = it }, label = { Text("AI Endpoint") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(apiKey, { apiKey = it }, label = { Text("API Key") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(model, { model = it }, label = { Text("模型") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(syncEndpoint, { syncEndpoint = it }, label = { Text("同步 Endpoint（BYOK）") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(remoteUrl, { remoteUrl = it }, label = { Text("远程配置 URL") }, modifier = Modifier.fillMaxWidth())
                Text("本地数据为主；AI/同步仅在点击对应按钮时请求；不实现自动发送、自动点击、hook 或改包。暧昧推进建议遵守自愿、尊重边界、非露骨、可随时停止。", fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                SettingsStore.save(context, AiSettings(endpoint.trim(), apiKey.trim(), model.trim(), syncEndpoint.trim(), remoteUrl.trim()))
                Toast.makeText(context, "设置已保存", Toast.LENGTH_SHORT).show()
                onDismiss()
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}