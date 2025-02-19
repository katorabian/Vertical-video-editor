package com.katorabian.editor.base

const val EMPTY_STRING = ""
const val SPACE = " "
const val DOT = "."
const val SLASH = "/"
const val ZERO = 0
const val ZERO_LONG = 0L
const val ZERO_FLOAT = 0F
const val ZERO_DOUBLE = 0.0
const val ONE = 1
const val ONE_DOUBLE = 1.0
const val NOT_FOUND = -1
const val FILE_LIMIT_SIZE = 1024L * 1024 * 300L
const val BASE_FETCH_LIMIT = 16
const val FILENAME_FORMAT = "yyyy-MM-dd-HH-mm-ss-SSS"
const val IMAGE_KEY = "image"
const val VIDEO_KEY = "video"
const val IMAGE_PNG_EXT = "png"
const val IMAGE_JPEG_EXT = "jpeg"
const val IMAGE_JPG_EXT = "jpg"
const val IMAGE_GIF_EXT = "gif"
const val IMAGE_WEBP_EXT = "webp"
const val IMAGE_HEIC_EXT = "heic"
val IMAGE_EXT = arrayOf(
    IMAGE_JPG_EXT,
    IMAGE_PNG_EXT,
    IMAGE_JPEG_EXT,
    IMAGE_GIF_EXT,
    IMAGE_WEBP_EXT,
    IMAGE_HEIC_EXT
)
const val VIDEO_MP4_EXT = "mp4"
const val VIDEO_AVI_EXT = "avi"
const val VIDEO_MOV_EXT = "mov"
const val VIDEO_WEBM = "webm"
const val MIMETYPE_IMAGE_JPG = "$IMAGE_KEY/$IMAGE_JPEG_EXT"
const val MIMETYPE_VIDEO_MP4 = "$VIDEO_KEY/$VIDEO_MP4_EXT"
val SUPPORTED_VIDEO_EXT = arrayOf(
    VIDEO_MP4_EXT,
    VIDEO_AVI_EXT,
    VIDEO_MOV_EXT
)