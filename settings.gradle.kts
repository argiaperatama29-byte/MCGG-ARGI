name: Build MCGGTracker APK

on:
  workflow_dispatch:
  push:
    branches:
      - main

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout repository
        uses: actions/checkout@v4

      - name: Generate Android Project Files
        run: |
          mkdir -p gradle/wrapper
          mkdir -p app/src/main/java/com/example/mcggtracker
          mkdir -p app/src/main/assets
          mkdir -p app/src/main/res/values
          mkdir -p app/src/main/res/drawable

          cat << 'EOF' > settings.gradle.kts
          pluginManagement {
              repositories {
                  google()
                  mavenCentral()
                  gradlePluginPortal()
              }
          }
          dependencyResolutionManagement {
              repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
              repositories {
                  google()
                  mavenCentral()
              }
          }
          rootProject.name = "MCGGTracker"
          include(":app")
          EOF

          cat << 'EOF' > build.gradle.kts
          plugins {
              id("com.android.application") version "8.5.2" apply false
              id("org.jetbrains.kotlin.android") version "1.9.24" apply false
          }
          EOF

          cat << 'EOF' > gradle.properties
          org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
          android.useAndroidX=true
          kotlin.code.style=official
          EOF

          cat << 'EOF' > gradle/wrapper/gradle-wrapper.properties
          distributionBase=GRADLE_USER_HOME
          distributionPath=wrapper/dists
          distributionUrl=https\://services.gradle.org/distributions/gradle-8.7-bin.zip
          zipStoreBase=GRADLE_USER_HOME
          zipStorePath=wrapper/dists
          EOF

          cat << 'EOF' > app/build.gradle.kts
          plugins {
              id("com.android.application")
              id("org.jetbrains.kotlin.android")
          }

          android {
              namespace = "com.example.mcggtracker"
              compileSdk = 34

              defaultConfig {
                  applicationId = "com.example.mcggtracker"
                  minSdk = 24
                  targetSdk = 34
                  versionCode = 1
                  versionName = "1.0"
              }

              buildTypes {
                  release {
                      isMinifyEnabled = false
                      proguardFiles(
                          getDefaultProguardFile("proguard-android-optimize.txt"),
                          "proguard-rules.pro"
                      )
                  }
              }

              compileOptions {
                  sourceCompatibility = JavaVersion.VERSION_17
                  targetCompatibility = JavaVersion.VERSION_17
              }

              kotlinOptions {
                  jvmTarget = "17"
              }
          }

          dependencies {
              implementation("androidx.core:core-ktx:1.13.1")
              implementation("androidx.appcompat:appcompat:1.7.0")
              implementation("com.google.android.material:material:1.12.0")
              implementation("com.google.mlkit:text-recognition:16.0.1")
          }
          EOF

          cat << 'EOF' > app/src/main/AndroidManifest.xml
          <?xml version="1.0" encoding="utf-8"?>
          <manifest xmlns:android="http://schemas.android.com/apk/res/android">

              <uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />
              <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
              <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION" />
              <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />

              <application
                  android:allowBackup="true"
                  android:icon="@drawable/ic_launcher"
                  android:label="@string/app_name"
                  android:roundIcon="@drawable/ic_launcher"
                  android:supportsRtl="true"
                  android:theme="@style/Theme.MCGGTracker">

                  <activity
                      android:name=".MainActivity"
                      android:exported="true">
                      <intent-filter>
                          <action android:name="android.intent.action.MAIN" />
                          <category android:name="android.intent.category.LAUNCHER" />
                      </intent-filter>
                  </activity>

                  <service
                      android:name=".FloatingTrackerService"
                      android:enabled="true"
                      android:exported="false"
                      android:foregroundServiceType="mediaProjection" />
              </application>

          </manifest>
          EOF

          cat << 'EOF' > app/src/main/res/values/strings.xml
          <resources>
              <string name="app_name">MCGG Tracker</string>
          </resources>
          EOF

          cat << 'EOF' > app/src/main/res/values/themes.xml
          <resources>
              <style name="Theme.MCGGTracker" parent="Theme.MaterialComponents.DayNight.DarkActionBar" />
          </resources>
          EOF

          cat << 'EOF' > app/src/main/res/drawable/ic_launcher.xml
          <vector xmlns:android="http://schemas.android.com/apk/res/android"
              android:width="48dp"
              android:height="48dp"
              android:viewportWidth="24"
              android:viewportHeight="24">
              <path
                  android:fillColor="#FACC15"
                  android:pathData="M12,2L15,8L22,9L17,14L18,21L12,18L6,21L7,14L2,9L9,8Z" />
          </vector>
          EOF

          cat << 'EOF' > app/src/main/java/com/example/mcggtracker/MainActivity.kt
          package com.example.mcggtracker

          import android.Manifest
          import android.app.Activity
          import android.content.Intent
          import android.content.pm.PackageManager
          import android.media.projection.MediaProjectionManager
          import android.net.Uri
          import android.os.Build
          import android.os.Bundle
          import android.provider.Settings
          import android.widget.Button
          import android.widget.LinearLayout
          import android.widget.TextView
          import android.widget.Toast
          import androidx.activity.result.contract.ActivityResultContracts
          import androidx.appcompat.app.AppCompatActivity
          import androidx.core.content.ContextCompat

          class MainActivity : AppCompatActivity() {

              private val screenCaptureLauncher = registerForActivityResult(
                  ActivityResultContracts.StartActivityForResult()
              ) { result ->
                  if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                      startFloatingService(result.resultCode, result.data!!)
                  } else {
                      startFloatingService(Activity.RESULT_CANCELED, null)
                      Toast.makeText(this, "Overlay aktif tanpa Auto-OCR layar", Toast.LENGTH_SHORT).show()
                  }
              }

              override fun onCreate(savedInstanceState: Bundle?) {
                  super.onCreate(savedInstanceState)

                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                      if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                          != PackageManager.PERMISSION_GRANTED
                      ) {
                          requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
                      }
                  }

                  val layout = LinearLayout(this).apply {
                      orientation = LinearLayout.VERTICAL
                      setPadding(48, 80, 48, 48)
                  }

                  val title = TextView(this).apply {
                      text = "MCGG Opponent Tracker"
                      textSize = 22f
                  }

                  val btnStart = Button(this).apply {
                      text = "Aktifkan Pop-up Mengambang"
                      setOnClickListener { checkOverlayAndStart() }
                  }

                  val btnStop = Button(this).apply {
                      text = "Matikan Pop-up"
                      setOnClickListener {
                          stopService(Intent(this@MainActivity, FloatingTrackerService::class.java))
                      }
                  }

                  layout.addView(title)
                  layout.addView(btnStart)
                  layout.addView(btnStop)
                  setContentView(layout)
              }

              private fun checkOverlayAndStart() {
                  if (!Settings.canDrawOverlays(this)) {
                      val intent = Intent(
                          Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                          Uri.parse("package:$packageName")
                      )
                      startActivity(intent)
                      Toast.makeText(this, "Aktifkan izin 'Tampilkan di atas aplikasi lain' lalu klik lagi", Toast.LENGTH_LONG).show()
                      return
                  }

                  val mpManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                  screenCaptureLauncher.launch(mpManager.createScreenCaptureIntent())
              }

              private fun startFloatingService(resultCode: Int, data: Intent?) {
                  val serviceIntent = Intent(this, FloatingTrackerService::class.java).apply {
                      putExtra("RESULT_CODE", resultCode)
                      if (data != null) putExtra("DATA", data)
                  }
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                      startForegroundService(serviceIntent)
                  } else {
                      startService(serviceIntent)
                  }
              }
          }
          EOF

          cat << 'EOF' > app/src/main/java/com/example/mcggtracker/FloatingTrackerService.kt
          package com.example.mcggtracker

          import android.app.*
          import android.content.Intent
          import android.graphics.Bitmap
          import android.graphics.PixelFormat
          import android.hardware.display.DisplayManager
          import android.hardware.display.VirtualDisplay
          import android.media.ImageReader
          import android.media.projection.MediaProjection
          import android.media.projection.MediaProjectionManager
          import android.os.Build
          import android.os.IBinder
          import android.view.*
          import android.webkit.WebView
          import android.widget.LinearLayout
          import android.widget.TextView
          import com.google.mlkit.vision.common.InputImage
          import com.google.mlkit.vision.text.TextRecognition
          import com.google.mlkit.vision.text.latin.TextRecognizerOptions

          class FloatingTrackerService : Service() {

              private lateinit var windowManager: WindowManager
              private lateinit var overlayView: View
              private var mediaProjection: MediaProjection? = null
              private var virtualDisplay: VirtualDisplay? = null
              private var imageReader: ImageReader? = null
              private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

              override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
                  startForegroundNotification()
                  setupFloatingOverlay()

                  val resultCode = intent?.getIntExtra("RESULT_CODE", Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
                  val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                      intent?.getParcelableExtra("DATA", Intent::class.java)
                  } else {
                      @Suppress("DEPRECATION")
                      intent?.getParcelableExtra("DATA")
                  }

                  if (resultCode == Activity.RESULT_OK && data != null) {
                      val mpManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                      mediaProjection = mpManager.getMediaProjection(resultCode, data)
                      startScreenOcrLoop()
                  }
                  return START_STICKY
              }

              private fun startForegroundNotification() {
                  val channelId = "mcgg_tracker_channel"
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                      val channel = NotificationChannel(channelId, "MCGG Overlay Service", NotificationManager.IMPORTANCE_LOW)
                      getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
                  }
                  val notification = Notification.Builder(this, channelId)
                      .setContentTitle("MCGG Tracker Aktif")
                      .setContentText("Mendeteksi rotasi lawan di latar belakang...")
                      .setSmallIcon(android.R.drawable.ic_menu_compass)
                      .build()
                  startForeground(101, notification)
              }

              private fun setupFloatingOverlay() {
                  windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
                  val layoutParams = WindowManager.LayoutParams(
                      720, 520,
                      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                          WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                      else WindowManager.LayoutParams.TYPE_PHONE,
                      WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                      PixelFormat.TRANSLUCENT
                  ).apply {
                      gravity = Gravity.TOP or Gravity.START
                      x = 20
                      y = 120
                  }

                  val container = LinearLayout(this).apply {
                      orientation = LinearLayout.VERTICAL
                      setBackgroundColor(0xEE0F172A.toInt())
                  }

                  val dragBar = TextView(this).apply {
                      text = "  ⠿ Geser Jendela MCGG Tracker"
                      setTextColor(0xFFFACC15.toInt())
                      textSize = 12f
                      setPadding(16, 12, 16, 12)
                  }

                  var initialX = 0
                  var initialY = 0
                  var initialTouchX = 0f
                  var initialTouchY = 0f

                  dragBar.setOnTouchListener { _, event ->
                      when (event.action) {
                          MotionEvent.ACTION_DOWN -> {
                              initialX = layoutParams.x
                              initialY = layoutParams.y
                              initialTouchX = event.rawX
                              initialTouchY = event.rawY
                              true
                          }
                          MotionEvent.ACTION_MOVE -> {
                              layoutParams.x = initialX + (event.rawX - initialTouchX).toInt()
                              layoutParams.y = initialY + (event.rawY - initialTouchY).toInt()
                              windowManager.updateViewLayout(overlayView, layoutParams)
                              true
                          }
                          else -> false
                      }
                  }

                  val webView = WebView(this).apply {
                      settings.javaScriptEnabled = true
                      settings.domStorageEnabled = true
                      loadUrl("file:///android_asset/magic_chess_go_go_opponent_tracker.html")
                  }

                  container.addView(dragBar)
                  container.addView(webView)
                  overlayView = container
                  windowManager.addView(overlayView, layoutParams)
              }

              private fun startScreenOcrLoop() {
                  val metrics = resources.displayMetrics
                  imageReader = ImageReader.newInstance(metrics.widthPixels, metrics.heightPixels, PixelFormat.RGBA_8888, 2)
                  virtualDisplay = mediaProjection?.createVirtualDisplay(
                      "MCGG_OCR",
                      metrics.widthPixels, metrics.heightPixels, metrics.densityDpi,
                      DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                      imageReader?.surface, null, null
                  )

                  imageReader?.setOnImageAvailableListener({ reader ->
                      val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                      val plane = image.planes[0]
                      val buffer = plane.buffer
                      val pixelStride = plane.pixelStride
                      val rowStride = plane.rowStride
                      val rowPadding = rowStride - pixelStride * image.width

                      val bitmap = Bitmap.createBitmap(
                          image.width + rowPadding / pixelStride,
                          image.height, Bitmap.Config.ARGB_8888
                      )
                      bitmap.copyPixelsFromBuffer(buffer)
                      image.close()

                      val cropArea = Bitmap.createBitmap(bitmap, bitmap.width / 3, 20, bitmap.width / 3, 140)
                      val inputImage = InputImage.fromBitmap(cropArea, 0)

                      recognizer.process(inputImage).addOnSuccessListener { visionText ->
                          val detectedText = visionText.text.trim()
                          if (detectedText.isNotEmpty()) {
                              // Siap dihubungkan ke fungsi JS bila diperlukan
                          }
                      }
                  }, null)
              }

              override fun onDestroy() {
                  super.onDestroy()
                  if (::overlayView.isInitialized) windowManager.removeView(overlayView)
                  virtualDisplay?.release()
                  mediaProjection?.stop()
              }

              override fun onBind(intent: Intent?): IBinder? = null
          }
          EOF

      - name: Install Gradle CLI
        uses: gradle/actions/setup-gradle@v3

      - name: Build Debug APK
        run: gradle assembleDebug --no-daemon

      - name: Upload APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: MCGGTracker-debug-apk
          path: app/build/outputs/apk/debug/*.apk
