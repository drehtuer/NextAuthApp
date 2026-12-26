package de.drehtuer.nextauth

import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.XmlResourceParser
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.xmlpull.v1.XmlPullParser

/** The merged manifest, so also what a library adds to it. */
@RunWith(RobolectricTestRunner::class)
class ManifestTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `Android does not back up the app`() {
        assertEquals(0, context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }

    @Test
    fun `nothing is copied to the cloud or another phone`() {
        val domains = setOf("root", "file", "database", "sharedpref", "external")
        val rules = context.resources.getXml(R.xml.data_extraction_rules).use { it.excludedDomains() }
        assertEquals(mapOf("cloud-backup" to domains, "device-transfer" to domains), rules)
    }

    @Test
    fun `the app has only the permissions it needs`() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val permissions = info.requestedPermissions.orEmpty().filterNot { it.startsWith(context.packageName) }
        val needed = setOf(
            "android.permission.CAMERA",
            "android.permission.INTERNET",
            "android.permission.USE_BIOMETRIC",
        )
        assertEquals(needed, permissions.toSet())
    }

    /** The domains that are excluded completely, by the way of copying. */
    private fun XmlResourceParser.excludedDomains(): Map<String, Set<String>> = buildMap<String, MutableSet<String>> {
        var section = ""
        while (next() != XmlPullParser.END_DOCUMENT) {
            if (eventType != XmlPullParser.START_TAG) continue
            if (name == "exclude") {
                assertEquals(1, attributeCount)
                getOrPut(section) { mutableSetOf() } += getAttributeValue(null, "domain")
            } else {
                section = name
            }
        }
    }

    /** The screens make room for it themselves. Android would otherwise also move the window, and hide the field. */
    @Test
    fun `the keyboard does not move the window`() {
        val activity = ComponentName(context, MainActivity::class.java)
        assertEquals(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
            context.packageManager.getActivityInfo(activity, 0).softInputMode,
        )
    }
}
