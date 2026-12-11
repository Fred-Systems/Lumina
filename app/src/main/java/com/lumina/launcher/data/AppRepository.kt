package com.lumina.launcher.data

import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.provider.Telephony
import android.net.Uri
import com.lumina.launcher.model.AppInfo
import com.lumina.launcher.model.IconShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import com.lumina.launcher.data.UsageEventEntity
import kotlinx.coroutines.withContext

data class ContactResult(val name: String, val number: String, val uri: Uri?)
data class MessageThreadResult(val address: String, val body: String, val date: Long, val threadId: Long = 0, val contactName: String? = null)
data class FileResult(val name: String, val uri: Uri, val size: Long)

class AppRepository(private val context: Context) {

    private val pm: PackageManager = context.packageManager
    private val metaDao = LuminaDatabase.get(context).appMeta()
    private val hiddenDao = LuminaDatabase.get(context).hiddenApps()

    suspend fun loadApps(): List<AppInfo> = withContext(Dispatchers.IO) {
        val hidden = hiddenDao.all().map { it.packageName }.toSet()
        val meta = metaDao.flow().first().associateBy { it.packageName }

        val launchables = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        val mainIntent = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
            addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        }

        launchables.mapNotNull { appInfo ->
            if (appInfo.packageName == context.packageName) return@mapNotNull null
            val activities = pm.queryIntentActivities(mainIntent, 0)
            val resolved = activities.firstOrNull { it.activityInfo.packageName == appInfo.packageName }
                ?: return@mapNotNull null
            val label = runCatching { resolved.loadLabel(pm).toString() }
                .getOrDefault(appInfo.packageName)
            val m = meta[appInfo.packageName]
            AppInfo(
                packageName = appInfo.packageName,
                activityName = resolved.activityInfo.name,
                label = label,
                icon = runCatching { resolved.loadIcon(pm) }.getOrNull()
                    ?: runCatching { pm.getApplicationIcon(appInfo.packageName) }.getOrNull(),
                isSystem = (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0,
                category = m?.category ?: guessCategory(label, appInfo.packageName),
                customLabel = m?.customLabel,
                customIconUri = m?.customIconUri,
                iconShape = runCatching { IconShape.valueOf(m?.shape ?: "") }
                    .getOrDefault(IconShape.ROUNDED_SQUARE),
                usageCount = m?.usageCount ?: 0,
                lastUsed = m?.lastUsed ?: 0L,
                isHidden = appInfo.packageName in hidden
            )
        }.sortedBy { it.displayLabel.lowercase() }
    }

    suspend fun launch(app: AppInfo): Boolean = withContext(Dispatchers.Main) {
        runCatching {
            val intent = pm.getLaunchIntentForPackage(app.packageName)
            if (intent == null) {
                val i = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
                    addCategory(android.content.Intent.CATEGORY_LAUNCHER)
                    setPackage(app.packageName)
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(i)
            } else {
                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
            metaDao.recordUse(app.packageName, System.currentTimeMillis())
            recordHabit(app.packageName)
            true
        }.getOrDefault(false)
    }

    suspend fun searchContacts(query: String): List<ContactResult> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val results = mutableListOf<ContactResult>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID
        )
        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI, projection,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? OR ${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?",
            arrayOf("%$query%", "%$query%"), null
        )
        cursor?.use {
            val ni = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val pi = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val ci = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            while (it.moveToNext() && results.size < 30) {
                results.add(
                    ContactResult(
                        it.getString(ni) ?: "", it.getString(pi) ?: "",
                        Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_URI, it.getString(ci))
                    )
                )
            }
        }
        results.distinctBy { it.number }
    }

    suspend fun searchMessages(query: String): List<MessageThreadResult> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val results = mutableListOf<MessageThreadResult>()
        runCatching {
            val uri = Uri.parse("content://sms")
            val cursor = context.contentResolver.query(
                uri, arrayOf("address", "body", "date", "thread_id"), "body LIKE ?", arrayOf("%$query%"), "date DESC"
            )
            cursor?.use {
                val a = it.getColumnIndex("address"); val b = it.getColumnIndex("body")
                val d = it.getColumnIndex("date"); val t = it.getColumnIndex("thread_id")
                while (it.moveToNext() && results.size < 30) {
                    val address = it.getString(a) ?: ""
                    results.add(MessageThreadResult(address, it.getString(b) ?: "", it.getLong(d),
                        if (t >= 0) it.getLong(t) else 0L, contactNameFor(address)))
                }
            }
        }
        results
    }

    suspend fun searchFiles(query: String): List<FileResult> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val results = mutableListOf<FileResult>()
        val base = android.os.Environment.getExternalStorageDirectory()
        try {
            base.walkTopDown().maxDepth(4)
                .filter { it.isFile && it.name.contains(query, true) }
                .take(40)
                .forEach { results.add(FileResult(it.name, Uri.fromFile(it), it.length())) }
        } catch (_: Exception) { }
        results
    }

    /** Records an app launch for habit learning (time-of-day patterns). On by default. */
    suspend fun recordHabit(pkg: String) {
        runCatching {
            if (!Settings(context).habitLearning.first()) return
            val now = System.currentTimeMillis()
            LuminaDatabase.get(context).usage().add(
                UsageEventEntity(packageName = pkg, start = now, end = now, durationMillis = 0L)
            )
        }
    }

    /** Opens two apps side by side in split screen (multi-window halves). */
    suspend fun launchSplit(primaryPkg: String, secondaryPkg: String): Boolean = withContext(Dispatchers.Main) {
        runCatching {
            if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.N) return@runCatching false
            val metrics = context.resources.displayMetrics
            val w = metrics.widthPixels; val h = metrics.heightPixels
            val landscape = w > h
            val halfBounds = if (landscape) listOf(
                android.graphics.Rect(0, 0, w / 2, h),
                android.graphics.Rect(w / 2, 0, w, h)
            ) else listOf(
                android.graphics.Rect(0, 0, w, h / 2),
                android.graphics.Rect(0, h / 2, w, h)
            )
            fun launchInBounds(pkg: String, bounds: android.graphics.Rect): Boolean {
                val intent = pm.getLaunchIntentForPackage(pkg) ?: return false
                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                val options = android.app.ActivityOptions.makeBasic()
                options.setLaunchBounds(bounds)
                context.startActivity(intent, options.toBundle())
                return true
            }
            val firstOk = launchInBounds(primaryPkg, halfBounds[0])
            val secondOk = launchInBounds(secondaryPkg, halfBounds[1])
            if (firstOk) metaDao.recordUse(primaryPkg, System.currentTimeMillis())
            if (secondOk) metaDao.recordUse(secondaryPkg, System.currentTimeMillis())
            if (firstOk) recordHabit(primaryPkg)
            if (secondOk) recordHabit(secondaryPkg)
            firstOk && secondOk
        }.getOrDefault(false)
    }

    private fun contactNameFor(number: String): String? = runCatching {
        val uri = Uri.withAppendedPath(
            android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        context.contentResolver.query(uri,
            arrayOf(android.provider.ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    fun dial(number: String) {
        val intent = android.content.Intent(android.content.Intent.ACTION_DIAL).apply {
            data = Uri.parse("tel:$number")
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    companion object {
        private val CATEGORY_KEYWORDS = mapOf(
            "Communication" to listOf("whatsapp", "telegram", "messenger", "signal", "sms", "mail", "gmail", "outlook"),
            "Social" to listOf("facebook", "instagram", "tiktok", "twitter", "snapchat", "reddit", "linkedin"),
            "Media" to listOf("youtube", "spotify", "netflix", "music", "video", "photo", "gallery", "camera", "vlc"),
            "Games" to listOf("game", "play", "chess", "minecraft", "roblox", "pubg"),
            "Tools" to listOf("settings", "clock", "calendar", "calculator", "files", "browser", "chrome", "maps", "drive"),
            "Shopping" to listOf("amazon", "shop", "ebay", "walmart", "aliexpress"),
            "Finance" to listOf("bank", "pay", "wallet", "cash", "crypto", "paypal"),
            "Health" to listOf("health", "fit", "step", "workout", "meditat")
        )

        fun guessCategory(label: String, pkg: String): String {
            val text = "$label $pkg".lowercase()
            return CATEGORY_KEYWORDS.entries.firstOrNull { (_, keys) ->
                keys.any { text.contains(it) }
            }?.key ?: "Other"
        }
    }
}
