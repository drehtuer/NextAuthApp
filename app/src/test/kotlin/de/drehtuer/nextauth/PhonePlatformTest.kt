package de.drehtuer.nextauth

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import de.drehtuer.nextauth.ui.scan.CameraAccess
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class PhonePlatformTest {
    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val objects = AppObjects(application)
    private val controller = Robolectric.buildActivity(ComponentActivity::class.java)
    private val activity = controller.get()
    private val platform = PhonePlatform(activity) { objects }.also { controller.setup() }
    private val access get() = platform.cameraAccess.value

    private fun answer(isAllowed: Boolean) {
        val request = shadowOf(activity).lastRequestedPermission
        assertEquals(listOf(Manifest.permission.CAMERA), request.requestedPermissions.toList())
        val result = if (isAllowed) PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED
        activity.onRequestPermissionsResult(request.requestCode, request.requestedPermissions, intArrayOf(result))
    }

    @Test
    fun `asks for the camera and takes over the answer`() {
        platform.checkCamera()
        assertEquals(CameraAccess.OPEN, access)
        platform.requestCamera()
        answer(isAllowed = true)
        assertEquals(CameraAccess.ALLOWED, access)
    }

    @Test
    fun `the user can deny the camera`() {
        platform.requestCamera()
        answer(isAllowed = false)
        assertEquals(CameraAccess.DENIED, access)
    }

    @Test
    fun `notices that the user has changed the permission in the settings`() {
        shadowOf(application).grantPermissions(Manifest.permission.CAMERA)
        platform.checkCamera()
        assertEquals(CameraAccess.ALLOWED, access)
        shadowOf(application).denyPermissions(Manifest.permission.CAMERA)
        platform.checkCamera()
        assertEquals(CameraAccess.DENIED, access)
        platform.checkCamera()
        assertEquals(CameraAccess.DENIED, access)
    }

    @Test
    fun `opens the page of the app in the settings`() {
        platform.openAppSettings()
        val intent = shadowOf(activity).nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals(Uri.parse("package:de.drehtuer.nextauth"), intent.data)
    }

    @Test
    fun `opens a link in the browser, or nothing without one`() {
        platform.openLink("https://example.org/login")
        val intent = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals(Uri.parse("https://example.org/login"), intent.data)

        shadowOf(application).checkActivities(true)
        platform.openLink("https://example.org/login")
        assertNull(shadowOf(activity).nextStartedActivity)
    }

    @Test
    fun `an image comes from the system's picker, without access to the others`() {
        platform.pickImage()
        val request = shadowOf(activity).nextStartedActivityForResult
        assertEquals(MediaStore.ACTION_PICK_IMAGES, request.intent.action)
        assertEquals("image/*", request.intent.type)
        // The user can also go back without choosing.
        shadowOf(activity).receiveResult(request.intent, Activity.RESULT_CANCELED, null)
        assertNull(shadowOf(activity).lastRequestedPermission)
    }

    @Test
    fun `several images come from the same picker`() {
        platform.pickImages()
        val request = shadowOf(activity).nextStartedActivityForResult
        assertEquals(MediaStore.ACTION_PICK_IMAGES, request.intent.action)
        assertTrue(request.intent.getIntExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, 0) > 1)
        shadowOf(activity).receiveResult(request.intent, Activity.RESULT_CANCELED, null)
        assertNull(shadowOf(activity).lastRequestedPermission)
    }

    @Test
    fun `a copy goes to a place that the user chooses`() {
        platform.saveCopy("auth-2026-12-25.kdbx")
        val request = shadowOf(activity).nextStartedActivityForResult
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, request.intent.action)
        assertEquals("auth-2026-12-25.kdbx", request.intent.getStringExtra(Intent.EXTRA_TITLE))
        shadowOf(activity).receiveResult(request.intent, Activity.RESULT_CANCELED, null)
        assertEquals("0.1.0", platform.version)
    }
}
