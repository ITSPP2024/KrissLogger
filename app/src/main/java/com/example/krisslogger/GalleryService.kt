
package com.example.krisslogger

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.os.IBinder
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await

class GalleryService : Service() {

    private val firestore = FirebaseFirestore.getInstance()
    private lateinit var userPhoneNumber: String
    private var serviceJob: Job? = null

    companion object {
        private const val CHANNEL_ID = "GalleryServiceChannel"
        private const val NOTIFICATION_ID = 1
    }

    override fun onCreate() {
        super.onCreate()

        // Obtener número de teléfono
        val prefs = getSharedPreferences("KrissLoggerPrefs", Context.MODE_PRIVATE)
        userPhoneNumber = prefs.getString("phoneNumber", "unknown") ?: "unknown"
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())

        serviceJob = CoroutineScope(Dispatchers.IO).launch {
            // Esperar un poco antes de la primera ejecución
            delay(5000)

            while (isActive) {
                try {
                    logRecentPhotos()
                    delay(TimeUnit.HOURS.toMillis(6)) // Verificar cada 6 horas
                } catch (e: Exception) {
                    e.printStackTrace()
                    delay(TimeUnit.MINUTES.toMillis(30)) // Reintentar en 30 minutos si hay error
                }
            }
        }

        return START_STICKY
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Servicio de Galería",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Registrando fotos de la galería"
        }

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("KrissLogger")
            .setContentText("Registrando fotos...")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .build()
    }

    private suspend fun logRecentPhotos() {
        android.util.Log.d("GalleryService", "Iniciando logRecentPhotos para usuario: $userPhoneNumber")

        if (userPhoneNumber == "unknown") {
            android.util.Log.e("GalleryService", "Usuario desconocido, no se pueden registrar fotos")
            return
        }

        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, -30) // Últimos 30 días
        val thirtyDaysAgo = calendar.timeInMillis

        android.util.Log.d("GalleryService", "Buscando fotos desde: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(thirtyDaysAgo))}")

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATA,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.SIZE
        )

        val selection = "${MediaStore.Images.Media.DATE_TAKEN} >= ?"
        val selectionArgs = arrayOf(thirtyDaysAgo.toString())
        val sortOrder = "${MediaStore.Images.Media.DATE_TAKEN} DESC"

        try {
            val cursor: Cursor? = contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )

            cursor?.use { c ->
                android.util.Log.d("GalleryService", "Encontradas ${c.count} fotos en total")

                val dataColumn = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATA)
                val dateColumn = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
                val nameColumn = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val sizeColumn = c.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)

                var processedCount = 0
                var loggedCount = 0

                while (c.moveToNext()) {
                    val imagePath = c.getString(dataColumn)
                    val dateTaken = c.getLong(dateColumn)
                    val imageName = c.getString(nameColumn)
                    val imageSize = c.getLong(sizeColumn)

                    processedCount++
                    android.util.Log.d("GalleryService", "Procesando foto $processedCount: $imageName (${Date(dateTaken)})")

                    // Verificar si el archivo existe
                    val imageFile = File(imagePath)
                    if (!imageFile.exists()) {
                        android.util.Log.w("GalleryService", "Archivo no existe: $imagePath")
                        continue
                    }

                    // Verificar si la foto ya fue registrada
                    if (!isPhotoAlreadyLogged(imagePath, dateTaken)) {
                        android.util.Log.d("GalleryService", "Registrando nueva foto: $imageName")
                        logPhotoToFirestore(imagePath, dateTaken, imageName, imageSize)
                        loggedCount++
                        delay(1000) // Pausa entre registros
                    } else {
                        android.util.Log.d("GalleryService", "Foto ya registrada anteriormente: $imageName")
                    }
                }

                android.util.Log.d("GalleryService", "Proceso completado. Procesadas: $processedCount, Registradas: $loggedCount")
            } ?: android.util.Log.e("GalleryService", "No se pudo obtener cursor de galería")

        } catch (e: Exception) {
            android.util.Log.e("GalleryService", "Error al consultar galería", e)
        }
    }

    private suspend fun isPhotoAlreadyLogged(imagePath: String, dateTaken: Long): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                val photoDate = sdf.format(Date(dateTaken))

                val querySnapshot = firestore.collection("galleryLogs")
                    .document(userPhoneNumber)
                    .collection(photoDate)
                    .whereEqualTo("imagePath", imagePath)
                    .whereEqualTo("dateTaken", dateTaken)
                    .get()
                    .await()

                !querySnapshot.isEmpty
            } catch (e: Exception) {
                false // Si hay error, intentar registrar la foto
            }
        }
    }

    private suspend fun logPhotoToFirestore(imagePath: String, dateTaken: Long, imageName: String, imageSize: Long) {
        try {
            android.util.Log.d("GalleryService", "Iniciando registro de: $imageName")

            val imageFile = File(imagePath)
            if (!imageFile.exists()) {
                android.util.Log.e("GalleryService", "Archivo no existe: $imagePath")
                return
            }

            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val photoDate = sdf.format(Date(dateTaken))
            val timestamp = System.currentTimeMillis()

            // Guardar solo metadata en Firestore (sin subir archivo)
            val photoData = hashMapOf(
                "imageName" to imageName,
                "imagePath" to imagePath,
                "dateTaken" to dateTaken,
                "logTimestamp" to timestamp,
                "formattedDate" to SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(dateTaken)),
                "fileSize" to imageSize,
                "status" to "logged" // Indica que solo está registrada, no subida
            )

            val docPath = "galleryLogs/$userPhoneNumber/$photoDate"
            android.util.Log.d("GalleryService", "Guardando en Firestore: $docPath")

            firestore.collection("galleryLogs")
                .document(userPhoneNumber)
                .collection(photoDate)
                .add(photoData)
                .await()

            android.util.Log.d("GalleryService", "Foto registrada exitosamente en Firestore: $imageName")

        } catch (e: Exception) {
            android.util.Log.e("GalleryService", "Error al registrar foto: $imageName", e)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        serviceJob?.cancel()
    }
}
