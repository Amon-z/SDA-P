package com.schedule.assistant.sync

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.schedule.assistant.backup.BackupRepository
import com.schedule.assistant.data.db.AppDatabase
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * 云盘 / NAS 同步的端到端验证（跑在真机或模拟器上，需要一个可用的 WebDAV 服务）。
 *
 * 默认地址为模拟器访问宿主机的 10.0.2.2:8888，可用 tools/webdav_test_server.py 启动：
 *   python tools/webdav_test_server.py 8888
 *
 * 真机测试时把 DAV_URL 改成局域网地址即可。
 */
@RunWith(AndroidJUnit4::class)
class SyncEndToEndTest {

    private val serverUrl = "http://10.0.2.2:8888/"
    private val user = "test"
    private val password = "test123"

    private lateinit var db: AppDatabase
    private lateinit var backup: BackupRepository
    private lateinit var store: SyncSettingsStore
    private lateinit var repository: SyncRepository
    private lateinit var context: android.content.Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        // 每次测试用独立的 DataStore 文件，避免互相污染
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) {
            File(context.filesDir, "sync-test-${System.nanoTime()}.preferences_pb")
        }
        store = SyncSettingsStore(dataStore)
        backup = BackupRepository(context, db)
        repository = SyncRepository(context, backup, WebDavClient(), store)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun seedShift(date: String, note: String = "") {
        val typeId = db.shiftTypeDao().getAll().firstOrNull()?.id
            ?: db.shiftTypeDao().insert(ShiftTypeEntity(name = "早班", startTime = "08:00", endTime = "18:00"))
        db.shiftDao().insert(
            ShiftEntity(date = date, shiftTypeId = typeId, startTime = "08:00", endTime = "18:00", note = note)
        )
    }

    @Test
    fun 首次同步会把本机数据上传到WebDAV() = runBlocking {
        seedShift("2026-09-20", "端到端测试")
        repository.saveSettings(
            enabled = true, serverUrl = serverUrl, username = user,
            password = password, remotePath = "e2e-test/sync.json", autoSyncEnabled = false
        )

        val message = repository.syncNow()
        assertTrue("同步结果：$message", message.startsWith("同步完成"))

        // 远端应该已经有文件，且能解析出我们刚写入的排班
        val client = WebDavClient()
        val downloaded = client.download("${serverUrl}e2e-test/sync.json", user, password)
        assertTrue(downloaded is DavResult.Ok)
        val bytes = (downloaded as DavResult.Ok).value
        assertTrue(bytes != null && bytes.isNotEmpty())
        val payload = backup.decode(String(bytes!!, Charsets.UTF_8))
        assertTrue(payload != null)
        assertTrue(payload!!.shifts.any { it.note == "端到端测试" })
    }

    @Test
    fun 第二次同步会把远端新增合并回本地() = runBlocking {
        seedShift("2026-09-21", "本机数据")
        repository.saveSettings(
            enabled = true, serverUrl = serverUrl, username = user,
            password = password, remotePath = "e2e-merge/sync.json", autoSyncEnabled = false
        )
        // 第一次同步：上传本机数据
        repository.syncNow()

        // 模拟"另一台设备"：直接往服务器写一个带新排班的备份
        val remotePayload = backup.buildPayload().let { p ->
            p.copy(
                shifts = p.shifts + p.shifts.first().copy(
                    id = 999, date = "2026-09-25", note = "来自另一台设备"
                )
            )
        }
        val upload = WebDavClient().upload(
            "${serverUrl}e2e-merge/sync.json", user, password,
            backup.encode(remotePayload).toByteArray(Charsets.UTF_8)
        )
        assertTrue(upload is DavResult.Ok)

        // 第二次同步：应该把远端那条合并进来，并且本机数据不丢
        val message = repository.syncNow()
        assertTrue("同步结果：$message", message.startsWith("同步完成"))

        val dates = db.shiftDao().getAllOnce().map { it.date }
        assertTrue("本机数据应保留：$dates", dates.contains("2026-09-21"))
        assertTrue("远端新增应合并进来：$dates", dates.contains("2026-09-25"))
    }

    @Test
    fun 账号密码错误时给出明确提示() = runBlocking {
        repository.saveSettings(
            enabled = true, serverUrl = serverUrl, username = "test",
            password = "wrong-password", remotePath = "e2e-auth/sync.json", autoSyncEnabled = false
        )
        val message = repository.syncNow()
        assertTrue("应提示账号或密码问题，实际：$message", message.contains("密码"))
    }

    @Test
    fun 关闭同步时不会做任何改动() = runBlocking {
        seedShift("2026-09-22", "关闭同步")
        repository.saveSettings(
            enabled = false, serverUrl = serverUrl, username = user,
            password = password, remotePath = "e2e-off/sync.json", autoSyncEnabled = false
        )
        val message = repository.syncNow()
        assertEquals("同步未启用", message)
        // 本地数据原样保留，行为与纯本地版本一致
        assertEquals(1, db.shiftDao().count())
    }
}
