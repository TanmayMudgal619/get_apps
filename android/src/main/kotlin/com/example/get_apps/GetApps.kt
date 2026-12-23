package com.example.get_apps

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.Log
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

enum class AppType(val value: Int) {
    ALL(0),
    SYSTEM(1),
    USER(2);

    companion object {
        fun fromValue(value: Int): AppType {
            return values().find { it.value == value }
                ?: throw IllegalArgumentException("Invalid AppType value: $value")
        }
    }
}

enum class LaunchType(val value: Int) {
    ALL(0),
    LAUNCHABLE(1),
    NON_LAUNCHABLE(2);

    companion object {
        fun fromValue(value: Int): LaunchType {
            return values().find { it.value == value }
                ?: throw IllegalArgumentException("Invalid LaunchType value: $value")
        }
    }
}


class GetApps internal constructor(ctx: Context) {

    private var activity: Activity?
    private var context: Context = ctx
    private var apps: MutableList<Map<String, Any?>> = ArrayList()
    var isInitialized: Boolean = false

    init {
        activity = null
    }

    companion object {
        const val DEFAULT_ICON_SIZE = 96
        private const val MIN_ICON_SIZE = 16
        private const val MAX_ICON_SIZE = 512
    }

    fun initCore(){
        synchronized(this){
            if (isInitialized){
                Log.d("GetApps", "initCore: skipping initialization...")
                return
            }

            Log.d("GetApps", "initCore: initializing get apps...")
            val packageManager = context.packageManager
            apps = ArrayList()
            val installedApps = packageManager.getInstalledApplications(0)
            for (applicationInfo in installedApps) {
                addAppInList(applicationInfo.packageName, applicationInfo)
            }
            isInitialized = true
        }
    }

    /// Clear the cached app metadata list held by the plugin.
    fun clearCache() {
        synchronized(this) {
            apps = ArrayList()
            isInitialized = false
        }
    }

    fun getAppInfo(packageName: String, shouldInitialize: Boolean): Map<String, Any?>{
        if (initCheck(shouldInitialize)){
            val appMeta = apps.firstOrNull {
                it["packageName"] == packageName
            }
            if (appMeta == null){
                throw Exception("Package Name $packageName not found!")
            }
            // The cache only stores metadata; the icon is loaded on demand.
            return withIcon(appMeta)
        }
        try{
            return getAppInfoMap(
                context.packageManager,
                context.packageManager.getApplicationInfo(packageName, 0))
        }
        catch (_: PackageManager.NameNotFoundException){
            throw Exception("Package Name $packageName not found!")
        }
    }

    /// Return all apps with icons included.
    fun getAppsList(
        appType: AppType = AppType.ALL,
        launchType: LaunchType = LaunchType.ALL
    ): List<Map<String, Any?>> {
        return getAppsWithoutIconList(appType, launchType).map { withIcon(it) }
    }

    /// Return app metadata only, without loading or passing icon bytes.
    fun getAppsWithoutIconList(
        appType: AppType = AppType.ALL,
        launchType: LaunchType = LaunchType.ALL
    ): List<Map<String, Any?>> {
        initCheck()

        return apps.filter { app ->
            val matchesLaunchType = when (launchType) {
                LaunchType.ALL -> true
                LaunchType.LAUNCHABLE -> app["isLaunchable"] == true
                LaunchType.NON_LAUNCHABLE -> app["isLaunchable"] == false
            }

            val matchesAppType = when (appType) {
                AppType.ALL -> true
                AppType.SYSTEM -> app["isSystemApp"] == true
                AppType.USER -> app["isSystemApp"] == false
            }

            matchesLaunchType && matchesAppType
        }
    }

    /// Load a single app icon on demand and downsample it.
    fun getAppIcon(packageName: String, maxSize: Int = DEFAULT_ICON_SIZE): ByteArray {
        val applicationInfo = try {
            context.packageManager.getApplicationInfo(packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            throw Exception("Package Name $packageName not found!")
        }
        return loadIconBytes(context.packageManager, applicationInfo, maxSize)
    }


    fun openApp(packageName: String){
        initCheck()
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName);
        if (launchIntent == null){
            throw Exception("Can't open the app!")
        }
        try{
            context.startActivity(launchIntent);
        }
        catch (err: Exception){
            throw Exception("Can't open the app with error: $err")
        }
    }

    fun deleteApp(packageName: String){
        initCheck()
        if (activity == null){
            throw Exception("Null Activity")
        }
        try {
            val deleteIntent = Intent(Intent.ACTION_DELETE)
            deleteIntent.data = Uri.parse("package:$packageName")
            activity!!.startActivity(deleteIntent)
        }
        catch (err: Exception){
            throw Exception("Can't delete the app with error: $err")
        }
    }

    fun initCheck(shouldInitialize: Boolean = true): Boolean {
        if (!isInitialized && shouldInitialize){
            initCore()
        }
        return isInitialized
    }

    fun setActivity(activity: Activity?){
        this.activity = activity
    }

    fun removeApp(packageName: String){
        initCheck()
        removeAppFromList(packageName)
    }

    fun addApp(packageName: String){
        initCheck()
        addAppInList(packageName, null)
    }

    private fun removeAppFromList(packageName: String) {
        apps = apps.filter {
            it["packageName"].toString() != packageName
        } as ArrayList<Map<String, Any?>>
    }

    private fun addAppInList(packageName: String, applicationInfo: ApplicationInfo?) {
        val packageManager = context.packageManager;
        val appInfo = try {
            applicationInfo ?: packageManager.getApplicationInfo(packageName, 0)
        } catch (e: Exception) {
            Log.e("GetApps", "Error getting app info: $packageName", e)
            return
        }
        val appDataMap = getAppMetaMap(packageManager, appInfo)
        apps.add(appDataMap)
    }

    /// Build an app map with metadata plus full-size icon bytes.
    private fun withIcon(appMeta: Map<String, Any?>): Map<String, Any?> {
        val appInfoMap = HashMap<String, Any?>(appMeta)
        val packageName = appMeta["packageName"] as? String
        if (packageName == null) {
            appInfoMap["icon"] = ByteArray(0)
            return appInfoMap
        }
        val applicationInfo = try {
            context.packageManager.getApplicationInfo(packageName, 0)
        } catch (e: Exception) {
            Log.e("GetApps", "Error getting app info: $packageName", e)
            appInfoMap["icon"] = ByteArray(0)
            return appInfoMap
        }
        appInfoMap["icon"] = loadIconBytes(context.packageManager, applicationInfo, null)
        return appInfoMap
    }

    private fun getAppInfoMap(packageManager: PackageManager, applicationInfo: ApplicationInfo): Map<String, Any?> {
        val appInfoMap = HashMap<String, Any?>(getAppMetaMap(packageManager, applicationInfo))
        appInfoMap["icon"] = loadIconBytes(packageManager, applicationInfo, null)
        return appInfoMap
    }

    private fun getAppMetaMap(packageManager: PackageManager, applicationInfo: ApplicationInfo): Map<String, Any?> {
        val description = applicationInfo.loadDescription(packageManager)
        val packageInfo = packageManager.getPackageInfo(applicationInfo.packageName, 0)
        val isLaunchable = packageManager.getLaunchIntentForPackage(applicationInfo.packageName) != null
        val isSystemApp = (applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0) ||
                (applicationInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0)
        return mapOf(
            "appName" to applicationInfo.loadLabel(packageManager).toString(),
            "packageName" to applicationInfo.packageName,
            "description" to description,
            "versionName" to packageInfo.versionName,
            "versionCode" to packageInfo.versionCode,
            "isLaunchable" to isLaunchable,
            "isSystemApp" to isSystemApp
        )
    }

    /// Keep full-size icon behavior when maxSize is null; otherwise scale the icon within maxSize.
    private fun loadIconBytes(
        packageManager: PackageManager,
        applicationInfo: ApplicationInfo,
        maxSize: Int?
    ): ByteArray {
        val drawable = applicationInfo.loadIcon(packageManager)
        if (maxSize == null) {
            return compressDrawable(drawable)
        }
        return compressDownsampledDrawable(drawable, maxSize.coerceIn(MIN_ICON_SIZE, MAX_ICON_SIZE))
    }

    private fun compressDrawable(drawable: Drawable): ByteArray {
        return when (drawable) {
            is BitmapDrawable -> compressBitmap(drawable.bitmap)
            else -> {
                val bitmap = Bitmap.createBitmap(
                    drawable.intrinsicWidth.takeIf { it > 0 } ?: 1,
                    drawable.intrinsicHeight.takeIf { it > 0 } ?: 1,
                    Bitmap.Config.ARGB_8888
                )
                try {
                    val canvas = Canvas(bitmap)
                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                    drawable.draw(canvas)
                    compressBitmap(bitmap)
                } finally {
                    bitmap.recycle()
                }
            }
        }
    }

    private fun compressDownsampledDrawable(drawable: Drawable, maxSize: Int): ByteArray {
        val sourceWidth = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxSize
        val sourceHeight = drawable.intrinsicHeight.takeIf { it > 0 } ?: maxSize
        val scale = minOf(maxSize.toFloat() / sourceWidth, maxSize.toFloat() / sourceHeight)
        val targetWidth = if (scale < 1f) (sourceWidth * scale).roundToInt().coerceAtLeast(1) else sourceWidth
        val targetHeight = if (scale < 1f) (sourceHeight * scale).roundToInt().coerceAtLeast(1) else sourceHeight
        if (drawable is BitmapDrawable) {
            drawable.setFilterBitmap(true)
        }
        val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, targetWidth, targetHeight)
            drawable.draw(canvas)
            return compressBitmap(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun compressBitmap(bitmap: Bitmap): ByteArray {
        val stream = ByteArrayOutputStream()
        try {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            return stream.toByteArray()
        } finally {
            stream.close()
        }
    }
}
