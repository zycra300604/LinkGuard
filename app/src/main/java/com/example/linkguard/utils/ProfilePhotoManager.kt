package com.example.linkguard.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

object ProfilePhotoManager {

    private fun getPhotoFile(context: Context, userId: String): File {
        val safeId = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(context.filesDir, "profile_photo_$safeId.jpg")
    }

    fun hasProfilePhoto(context: Context, userId: String): Boolean {
        if (userId.isBlank()) return false
        return getPhotoFile(context, userId).exists()
    }

    fun getProfilePhotoFile(context: Context, userId: String): File? {
        if (userId.isBlank()) return null
        val file = getPhotoFile(context, userId)
        return if (file.exists()) file else null
    }

    fun saveProfilePhoto(context: Context, userId: String, sourceUri: Uri): Boolean {
        if (userId.isBlank()) return false
        return try {
            val rotation = getRotationFromExif(context, sourceUri)
            val bitmap = decodeSampledBitmapFromUri(context, sourceUri, 512, 512) ?: return false

            val rotatedBitmap = if (rotation != 0) {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
                    if (it != bitmap) bitmap.recycle()
                }
            } else {
                bitmap
            }

            val finalBitmap = scaleAndCropCenter(rotatedBitmap, 512, 512)
            if (finalBitmap != rotatedBitmap) {
                rotatedBitmap.recycle()
            }

            val targetFile = getPhotoFile(context, userId)
            FileOutputStream(targetFile).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            finalBitmap.recycle()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun deleteProfilePhoto(context: Context, userId: String): Boolean {
        if (userId.isBlank()) return false
        val file = getPhotoFile(context, userId)
        return if (file.exists()) file.delete() else true
    }

    private fun getRotationFromExif(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val exif = ExifInterface(inputStream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        } catch (_: Exception) {
            0
        }
    }

    private fun decodeSampledBitmapFromUri(context: Context, uri: Uri, reqWidth: Int, reqHeight: Int): Bitmap? {
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            }

            options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight)
            options.inJustDecodeBounds = false

            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
        val (height: Int, width: Int) = options.outHeight to options.outWidth
        var inSampleSize = 1

        if (height > reqHeight || width > reqWidth) {
            val halfHeight: Int = height / 2
            val halfWidth: Int = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun scaleAndCropCenter(source: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        val sourceWidth = source.width
        val sourceHeight = source.height
        val size = minOf(sourceWidth, sourceHeight)
        val x = (sourceWidth - size) / 2
        val y = (sourceHeight - size) / 2
        val cropped = Bitmap.createBitmap(source, x, y, size, size)
        val scaled = Bitmap.createScaledBitmap(cropped, targetWidth, targetHeight, true)
        if (cropped != source && cropped != scaled) {
            cropped.recycle()
        }
        return scaled
    }
}
