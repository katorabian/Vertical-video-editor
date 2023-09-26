package com.katorabian.editor.helper

internal const val ZERO_FLOAT = 0F
internal const val COORD_AXIS_MIN = 0
internal const val SINGLE_PART = 1 //video less then 15 sec => no need to cut
internal const val FIRST_PART = 1
internal const val MAX_PERCENT = 100
internal const val EVEN_DIVIDER = 2

internal const val ONE = 1
internal const val ONE_FLOAT = 1F
internal const val TWO = 2
internal const val TWO_DOUBLE = 2.0

internal const val VIDX_LOG_TAG = "vidx"

internal const val SRC_FILE_PATH_KEY = "src_file_path"
internal const val ROOT_VIEW_WIDTH = "root_view_width"
internal const val ROOT_VIEW_HEIGHT = "root_view_height"
internal const val VIDEO_X_COORD = "video_x_coord"
internal const val VIDEO_Y_COORD = "video_y_coord"
internal const val VIDEO_VIEW_WIDTH = "video_view_width"
internal const val VIDEO_VIEW_HEIGHT = "video_view_height"
internal const val MEDIA_WIDTH = "media_width"
internal const val MEDIA_HEIGHT = "media_height"
internal const val VIDEO_SCALE = "video_scale"
internal const val DOMINANT_COLOR = "dominant_color"

internal const val dateFormatPattern = "dd_mm_yyyy__hh_MM_ss"

object VideoEditorKeys {
    const val BROADCAST_ACTION = "com.katorabian.editor_service"
    const val PARAM_RESULT = "result"
    const val PARAM_COVER_RESULT = "result_cover"
    const val SET_USER_TAGS = "set_user_tags"
    const val META_PATH_RESULT = "meta_uri_result" //TODO Я никуда его не привязал? Оо
    const val SAVE_TO_STORAGE = "save_to_storage"
    const val FRIENDS = "friends"
}