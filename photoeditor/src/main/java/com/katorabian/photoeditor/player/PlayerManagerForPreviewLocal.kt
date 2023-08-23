package com.katorabian.photoeditor.player

import com.katorabian.photoeditor.player.base.BasePlayerManagerForPreview
import com.katorabian.photoeditor.ScaleType

class PlayerManagerForPreviewLocal(
    countMaxPlayer: Int = MAX_VIDEO_ITEM_COUNT,
    scaleType: ScaleType = ScaleType.CenterCrop
) : BasePlayerManagerForPreview(
    countMaxPlayer,
    scaleType,
    needTryLoadCover = false,
    coverDefault = false
)