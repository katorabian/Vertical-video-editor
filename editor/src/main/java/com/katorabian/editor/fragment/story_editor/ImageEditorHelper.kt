package com.katorabian.editor.fragment.story_editor

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import com.bumptech.glide.Glide
import com.chad.library.adapter.base.animation.AlphaInAnimation
import com.google.gson.Gson
import com.katorabian.editor.common.extensions.addDrawableListener
import com.katorabian.editor.common.extensions.showToast
import com.katorabian.editor.common.utils.KeyboardListener
import com.katorabian.editor.common.utils.hideKeyboard
import com.katorabian.editor.common.utils.showKeyboardDeprecated
import com.katorabian.editor.base.EMPTY_STRING
import com.katorabian.editor.base.NOT_FOUND
import com.katorabian.editor.base.ONE
import com.katorabian.editor.base.ZERO
import com.katorabian.editor.base.ZERO_DOUBLE
import com.katorabian.editor.base.ZERO_FLOAT
import com.katorabian.editor.core.SUFFIX_TEMP
import com.katorabian.editor.core.helpers.DateHelper
import com.katorabian.editor.core.helpers.DateHelper.toDateString
import com.katorabian.editor.core.helpers.DateHelper.toFullDateShortMonthDateString
import com.katorabian.editor.core.helpers.DateHelper.toTimeString
import com.katorabian.editor.core.helpers.RequestLocationHelper
import com.katorabian.editor.core.helpers.StaticHelpers
import com.katorabian.photoeditor.ScaleType
import com.katorabian.editor.core.models.setCompoundDrawableGradeToRight
import com.katorabian.editor.core.presentation.UiHelper.advVisible
import com.katorabian.editor.core.presentation.UiHelper.getDominantColor
import com.katorabian.editor.core.presentation.UiHelper.toBitmap
import com.katorabian.editor.core.presentation.component.photoEditor.FontPickerAdapter
import com.katorabian.editor.core.presentation.component.photoEditor.TextColorPickerAdapter
import com.katorabian.editor.core.presentation.component.photoEditor.TextEditorDialogFragment
import com.katorabian.editor.core.setData
import com.katorabian.editor.core.utils.ui.EditTextExtensions.setSafeText
import com.katorabian.editor.core.helpers.toHexString
import com.katorabian.editor.meta.EditorMetaDataDto
import com.katorabian.editor.meta.EditorMetaGeneralDto
import com.katorabian.editor.meta.EditorMetaItemDto
import com.katorabian.editor.model.EventModel
import com.katorabian.editor.model.Place
import com.katorabian.editor.model.PostModel
import com.katorabian.editor.model.ShareType
import com.katorabian.editor.model.StoryModel
import com.katorabian.editor.model.findPrimaryAttachment
import com.katorabian.editor.R
import com.katorabian.editor.databinding.ImageEditorBinding
import com.katorabian.editor.databinding.ItemStoryEditorAnnounceBinding
import com.katorabian.editor.databinding.ItemStoryEditorPostBinding
import com.katorabian.editor.databinding.ItemStoryEditorStoryBinding
import com.katorabian.editor.databinding.ItemStoryLocationStickerBinding
import com.katorabian.photoeditor.OnPhotoEditorListener
import com.katorabian.photoeditor.PhotoEditor
import com.katorabian.photoeditor.PhotoEditorImpl
import com.katorabian.photoeditor.PhotoEditorView
import com.katorabian.photoeditor.TextStyleBuilder
import com.katorabian.photoeditor.ViewType
import com.katorabian.photoeditor.player.PlayerManagerForStoryEditor
import com.katorabian.editor.HashTagItemSelectUiDiffCallback
import com.katorabian.editor.UserTagItemSelectUiDiffCallback
import com.katorabian.editor.adapter.BrvahHashTagAdapter
import com.katorabian.editor.adapter.BrvahUserTagAdapter
import com.katorabian.editor.adapter.HashTag
import com.katorabian.editor.adapter.UserTag
import com.katorabian.editor.fragment.sticker_selection.ResultMetaLocationSelectorFragment
import com.katorabian.editor.fragment.sticker_selection.ResultPopupMetaStickerSelectorFragment
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.io.File
import com.katorabian.editor.R as CoreR

class ImageEditorHelper(
    private val fragment: Fragment,
    private val done: (photoEditorView: PhotoEditorView, saveToStorage: Boolean, metafile: File?, setUserTags: List<String>?, friends: Boolean) -> Boolean,
    @Volatile private var switchAudio: ((audioSwitcher: ImageView) -> Unit)? = null,
    private val targetId: String? = null,
    private val shareType: ShareType? = null
) : OnPhotoEditorListener {

    private val locationRequester = RequestLocationHelper(fragment)
    private var seekBarInitialHeight = ZERO_FLOAT
        set(value) {
            if (field == ZERO_FLOAT) field = value
        }
    private var seekBarTrackingTouchNow = false
    private var seekBarIndependentNow: Boolean = false
    private fun updateSeekBar(value: Float, independently: Boolean = true) {
        if (independently) seekBarIndependentNow = true
        binding?.textSizeSeekbar?.value = value
        seekBarIndependentNow = false
    }

    private var isKeyboardHidingEventActivated = false

    val mPhotoEditor by lazy { buildPhotoEditor() }
    private var mTxtCurrentTool: TextView? = null

    private val textColorPickerAdapter by lazy { TextColorPickerAdapter(fragment.requireActivity()) }
    private val fontPickerAdapter by lazy { FontPickerAdapter(fragment.requireActivity()) }

    private var binding: ImageEditorBinding? = null

    private val viewModel: StoryEditorViewModel by fragment.viewModel()

    private val adapterUserTag by lazy {
        BrvahUserTagAdapter(::itemUserClicked).apply {
            setDiffCallback(UserTagItemSelectUiDiffCallback)
            adapterAnimation = AlphaInAnimation(0.7F)
        }
    }

    private val adapterHashTag by lazy {
        BrvahHashTagAdapter(::itemHashClicked).apply {
            setDiffCallback(HashTagItemSelectUiDiffCallback)
            adapterAnimation = AlphaInAnimation(0.7F)
        }
    }

    private var setUserTag: MutableSet<UserTag> = mutableSetOf()

    private var postJob: Job? = null
    private var findViewTreeLifecycleOwnerJob: Job? = null
    private val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(
            "ImageEditorHelper error",
            null,
            throwable
        )
    }

    private fun itemUserClicked(tag: UserTag) {
        unselectText(newText = "@" + tag.name)
        setUserTag.add(tag)
    }

    private fun itemHashClicked(tag: HashTag) {
        unselectText(newText = tag.name)
    }

    @Volatile
    private var mainImageDrawn = false

    @Volatile
    private var avatarDrawn = false

    @Volatile
    private var saveStoryIntoGallery = false

    private var searchJob: Job? = null


    fun setPhotoEditorBackground(bitmap: Bitmap) {
        binding?.photoEditorView?.source?.setImageBitmap(bitmap)
    }

    fun addImageSticker(bitmap: Bitmap) {
        mPhotoEditor?.addImage(bitmap)
    }

    fun addTextSticker() {
        val styleBuilder = TextStyleBuilder()
        styleBuilder.withTextColor(Color.BLACK)
        mPhotoEditor?.addText(EMPTY_STRING, styleBuilder)
        binding?.textSizeSeekbar?.post {
            val frm = (mTxtCurrentTool?.parent?.parent as? FrameLayout) ?: return@post
            updateSeekBar(frm.scaleX * correctFactor, independently = true)
        }
    }

    fun addPostSticker(
        playerManager: PlayerManagerForStoryEditor,
        post: PostModel,
        onContentImageReady: ((ImageView, Drawable?) -> Unit)? = null
    ): ItemStoryEditorPostBinding? {
        return fragment.context?.let {
            val binding = ItemStoryEditorPostBinding.inflate(
                LayoutInflater.from(it), binding?.root as ViewGroup, false
            )
            binding.bindPost(playerManager, post, onContentImageReady)
            addContentViewSticker(binding)
            binding
        }
    }

    fun addStorySticker(
        playerManager: PlayerManagerForStoryEditor,
        story: StoryModel,
        onContentImageReady: ((ImageView, Drawable?) -> Unit)? = null
    ): ItemStoryEditorStoryBinding? {
        return fragment.context?.let {
            val binding = ItemStoryEditorStoryBinding.inflate(
                LayoutInflater.from(it), binding?.root as ViewGroup, false
            )
            binding.bindStory(playerManager, story, onContentImageReady)
            addContentViewSticker(binding)
            binding
        }
    }

    fun addEventSticker(
        event: EventModel,
        onContentImageReady: ((ImageView, Drawable?) -> Unit)? = null
    ): ItemStoryEditorAnnounceBinding? {
        return fragment.context?.let {
            val binding = ItemStoryEditorAnnounceBinding.inflate(
                LayoutInflater.from(it), binding?.root as ViewGroup, false
            )
            binding.bindEvent(event, onContentImageReady)
            addContentViewSticker(binding)
            binding
        }
    }

    fun addLocationSticker(style: ResultMetaLocationSelectorFragment, initData: Place): TextView? {
        return fragment.context?.let {
            val binding = ItemStoryLocationStickerBinding.inflate(
                LayoutInflater.from(it), binding?.photoEditorView, false
            )
            binding.bindLocation(style, initData)
            addContentViewSticker(binding, ::onLocationClick, ::onLocationLongClick)
            binding.itemStoryLocationSticker
        }
    }

    fun handleResultPopupMetaStickerSelectorFragment(result: ResultPopupMetaStickerSelectorFragment) {
        when (result) {
            ResultPopupMetaStickerSelectorFragment.LOCATION -> {
                onLocationLongClick()
            }

            ResultPopupMetaStickerSelectorFragment.HASHTAG -> addHashTagSticker()
            ResultPopupMetaStickerSelectorFragment.TAG -> addTagSticker()
            else -> Unit
        }
        binding?.textSizeSeekbar?.post {
            val frm = (mTxtCurrentTool?.parent?.parent as? FrameLayout) ?: return@post
            updateSeekBar(frm.scaleX * correctFactor, independently = true)
        }
    }

    private fun addHashTagSticker() {
        val styleBuilder = TextStyleBuilder()
        val startStickerTextColor = Color.parseColor("#F23D3D")
        styleBuilder.withTextColor(startStickerTextColor)
        mPhotoEditor?.addHashTag("#", styleBuilder, ::hashTagChangeTextCallback)
    }

    private fun hashTagChangeTextCallback(newHashTag: String) {
        adapterHashTag.setNewInstance(mutableListOf())
        binding?.apply {
            rvTags.adapter = adapterHashTag
            flTagsContainer.advVisible(true)
            pbTagsHolder.advVisible(true)
        }
        viewModel.searchHashTags(newHashTag, 1, 10) {
            if (it == null) {
                fragment.showToast(CoreR.string.result_none)
                return@searchHashTags
            }
            binding?.pbTagsHolder?.advVisible(null)
            adapterHashTag.setData(it.map { HashTag(it.tag) })
        }
    }

    private fun addTagSticker() {
        val styleBuilder = TextStyleBuilder()
        val startStickerTextColor = Color.parseColor("#F23D3D")
        styleBuilder.withTextColor(startStickerTextColor)
        mPhotoEditor?.addTag("@", styleBuilder, ::tagChangeTextCallback)
    }

    private fun tagChangeTextCallback(newTag: String) {
        adapterUserTag.setNewInstance(mutableListOf())
        binding?.apply {
            rvTags.adapter = adapterUserTag
            flTagsContainer.advVisible(true)
            pbTagsHolder.advVisible(true)
        }
        searchJob = fragment.viewLifecycleOwner.lifecycleScope.launch(coroutineExceptionHandler) {
            viewModel.searchUsers(newTag, 1, 10, this) {
                if (it == null) {
                    fragment.showToast(CoreR.string.result_none)
                    searchJob?.cancel()
                    searchJob = null
                    return@searchUsers
                }
                val userTags = it.map {
                    UserTag(it.username, it.id)
                }
                binding?.pbTagsHolder?.advVisible(null)
                adapterUserTag.setData(userTags)
                val equalsTag = userTags.find { it.name == newTag.drop(1) }
                if (equalsTag != null) setUserTag.add(equalsTag)
            }
        }
    }

    private fun getPublicationStickerView(): EditorMetaDataDto.FrameDto? {
        val root = binding?.photoEditorView ?: return null
        val stickerRoot: ViewGroup = root.findViewById(R.id.post_sticker)
            ?: root.findViewById(R.id.announce_sticker)
            ?: root.findViewById(R.id.story_sticker)
            ?: return null
        return root.buildEditorFrame(stickerRoot)
    }

    private fun EditorMetaDataDto.FrameDto.toEditorMetaItem() = targetId?.let { targetId ->
        EditorMetaItemDto(
            id = targetId,
            frame = this,
            widget = when (shareType) {
                ShareType.POST -> EditorMetaItemDto.WidjetDto.USERPOST
                ShareType.EVENT -> EditorMetaItemDto.WidjetDto.ANNOUNCE
                ShareType.STORY -> EditorMetaItemDto.WidjetDto.STORY
                else -> null
            }
        )
    }

    private fun getHashTagMetaAndSticker(): List<Pair<EditorMetaDataDto.FrameDto, TextView>> {
        val root = binding?.photoEditorView ?: return emptyList()
        val listOfTags = root.children
            .filter { child ->
                child.id == com.katorabian.photoeditor.R.id.item_story_hashtag_sticker
            }.mapNotNull { child ->
                val textView = findTextView(child) ?: return@mapNotNull null
                root.buildEditorFrame(child) to textView
            }.toList()
        return listOfTags
    }

    private fun findTextView(view: View): TextView? {
        return view.findViewById(com.katorabian.photoeditor.R.id.tvPhotoEditorText)
    }

    private fun mapHashTagStickersToEditorItems(
        hashtagList: List<Pair<EditorMetaDataDto.FrameDto, TextView>>
    ): List<EditorMetaItemDto> {
        return hashtagList.map {
            val textView = it.second
            val fontsStyles = FontPickerAdapter.getFontIcon(fragment.context ?: return emptyList())
            val index = fontsStyles.indexOf(textView.typeface)
            EditorMetaItemDto(
                text = EditorMetaDataDto.TextDto(
                    (textView.textSize / fragment.resources.displayMetrics.density).toInt(),
                    textView.text.toString(),
                    "#${textView.currentTextColor.toHexString()}",
                    style = FontPickerAdapter.getStringStyle(index)
                ),
                style = EditorMetaDataDto.StyleDto(textView.background.let { currentDrBg ->
                    val index = TextColorPickerAdapter.getDefaultColorBackground(
                        fragment.requireContext()
                    ).indexOf(currentDrBg)
                    if (index != NOT_FOUND) TextColorPickerAdapter.getDefaultColors(
                        fragment.requireContext()
                    )[index]
                    else Color.WHITE
                }.let { "#${it.toHexString()}" }, 10),
                frame = it.first,
                widget = EditorMetaItemDto.WidjetDto.HASHTAG,
            )
        }
    }

    private fun getLocationMetaAndSticker(): Pair<EditorMetaDataDto.FrameDto, TextView>? {
        return getLocationSticker()?.let {
            binding!!.photoEditorView.buildEditorFrame(it) to it
        }
    }

    private fun Pair<EditorMetaDataDto.FrameDto, TextView>?.toEditorMetaItem(): EditorMetaItemDto? {
        if (this == null) return null
        val pair = second.tag.toPlaceWithMetaPair()
        val place = pair?.first
        val resource = fragment.resources
        val drawable1 = ResourcesCompat.getDrawable(
            resource,
            CoreR.drawable.color_picker_1,
            null
        )
        val drawable2 =
            ResourcesCompat.getDrawable(
                resource,
                CoreR.drawable.dark_button_colorless,
                null
            )
        val drawable3 = ResourcesCompat.getDrawable(
            resource,
            CoreR.drawable.color_picker_0,
            null
        )
        val styleDto = EditorMetaDataDto.StyleDto(
            when (second.background.toBitmap()?.getDominantColor()) {
                drawable1?.toBitmap()?.getDominantColor() -> "#${0xFFFFFF.toHexString()}"
                drawable2?.toBitmap()?.getDominantColor() -> "#${0x6612485E.toHexString()}"
                drawable3?.toBitmap()?.getDominantColor() -> "#${0x00000000.toHexString()}"
                else -> "#${0xFFFFFF.toHexString()}"
            }, 10
        )
        return EditorMetaItemDto(
            widget = EditorMetaItemDto.WidjetDto.LOCATION,
            location = EditorMetaDataDto.LocationDto(
                place?.coordinate?.latitude ?: ZERO_DOUBLE,
                place?.coordinate?.longitude ?: ZERO_DOUBLE
            ),
            text = EditorMetaDataDto.TextDto(
                16,
                place?.placeAddress.toString(),
                "#${second.currentTextColor.toHexString()}",
                "roboto_regular"
            ),
            frame = first,
            style = styleDto
        )
    }

    private fun getTagMetaAndStickerViews(): List<Pair<EditorMetaDataDto.FrameDto, TextView>> {
        val listOfTags = mutableListOf<Pair<EditorMetaDataDto.FrameDto, TextView>>()
        val root = binding?.photoEditorView ?: return listOfTags

        for (n in ZERO..root.childCount) {
            root.getChildAt(n)?.let { child ->
                if (child.id == com.katorabian.photoeditor.R.id.item_story_tag_sticker) {
                    child.findViewById<TextView>(
                        com.katorabian.photoeditor.R.id.tvPhotoEditorText
                    )?.let {
                        listOfTags.add(root.buildEditorFrame(child) to it)
                    }
                }
            }
        }
        return listOfTags
    }

    private fun mapTagStickersToEditorItems(
        tagList: List<Pair<EditorMetaDataDto.FrameDto, TextView>>
    ): List<EditorMetaItemDto> {
        return tagList.map {
            val textView = it.second
            val fontsStyles = FontPickerAdapter.getFontIcon(fragment.context ?: return emptyList())
            val index = fontsStyles.indexOf(textView.typeface)
            EditorMetaItemDto(
                text = EditorMetaDataDto.TextDto(
                    fontSize = (textView.textSize / fragment.resources.displayMetrics.density).toInt(),
                    text = textView.text.toString(),
                    textColor = "#${textView.currentTextColor.toHexString()}",
                    style = FontPickerAdapter.getStringStyle(index)
                ),
                style = EditorMetaDataDto.StyleDto(textView.background.let { currentDrBg ->
                    val index = TextColorPickerAdapter.getDefaultColorBackground(
                        fragment.requireContext()
                    ).indexOf(currentDrBg)
                    if (index != -1) TextColorPickerAdapter.getDefaultColors(
                        fragment.requireContext()
                    )[index]
                    else Color.WHITE
                }.let { "#${it.toHexString()}" }, 10),
                frame = it.first,
                widget = EditorMetaItemDto.WidjetDto.TAG,
            )
        }
    }

    private fun ViewGroup.buildEditorFrame(container: View) = EditorMetaDataDto.FrameDto(
        container.scaleX,
        (width / 2 + container.translationX) / width,
        (height / 2 + container.translationY) / height,
        container.rotation,
        container.pivotX / container.width,
        container.pivotY / container.height
    )

    private fun addContentViewSticker(
        filledBinding: ViewBinding,
        onClickListener: ((View) -> Unit)? = null,
        onLongClickListener: (() -> Boolean)? = null,
    ) {
        mPhotoEditor?.addCustomSticker(filledBinding.root, onClickListener, onLongClickListener)
    }

    fun setImageBinding(binding: ImageEditorBinding) {
        this.binding = binding
        bindOnKeyboardEventSeekBarSliding(binding)

        binding.rvTextColorPicker.adapter = textColorPickerAdapter
        binding.rvTextFontPicker.adapter = fontPickerAdapter

        fontPickerAdapter.setOnColorPickerClickListener(fontPickerClickListener)
        binding.setClickListeners()

        binding.textSizeSeekbar.addOnChangeListener { slider, value, fromUser ->
            if (seekBarIndependentNow.not() && mTxtCurrentTool != null) {
                val tv = mTxtCurrentTool!!
                val ed = (tv.parent as? ViewGroup)?.findViewById<EditText>(
                    com.katorabian.photoeditor.R.id.edPhotoEditorText
                )
                ed?.let {
                    tv.text = ed.text
                    ed.isEnabled = true
                    tv.visibility = View.VISIBLE
                    ed.visibility = View.GONE

                    (mTxtCurrentTool?.parent?.parent as? FrameLayout)?.let { frm ->
                        frm.scaleX = binding.textSizeSeekbar.value / correctFactor
                        frm.scaleY = binding.textSizeSeekbar.value / correctFactor
                    } ?: return@addOnChangeListener

                    hideKeyboard(tv)
                }
            }
        }


        viewModel.collectResultNavigation(
            fragment,
            ::onMapsDialogFragmentFinished
        )
    }

    private fun onMapsDialogFragmentFinished(place: Place?) {
        if (place == null) return
        val locationSticker = getLocationSticker()
        if (locationSticker != null) {
            mTxtCurrentTool = locationSticker
            val statePair = locationSticker.tag.toPlaceWithMetaPair()
            val style = statePair?.second

            ItemStoryLocationStickerBinding.bind(locationSticker)
                .bindLocation(style ?: ResultMetaLocationSelectorFragment.CONTRAST, place)
            return
        }

        val textViewLocation =
            addLocationSticker(ResultMetaLocationSelectorFragment.CONTRAST, place) ?: return

        updateLocationSticker(textViewLocation, place, ResultMetaLocationSelectorFragment.CONTRAST)
        textViewLocation.setOnClickListener { onLocationClick(it as TextView) }
        textViewLocation.setOnLongClickListener { onLocationLongClick() }

        /** Реализация с выбором темы через диалог */
        /*fragment.viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val direction = NavGraphDirections
                .actionGlobalMetaLocationSelectorFragment(place.placeAddress.toString())
            /* Надо дождаться закрытия фрагмента, чтобы граф сработал */
            while (fragment.findNavController().currentDestination?.id == R.id.mapsDialogFragment) {
                // Дожидаемся появление нужного ЖЦ
            }
            withContext(Dispatchers.Main) {
                fragment.safeNavigate(direction)
            }
        }*/
    }

    private fun onLocationClick(view: View) {
        val location = (view as? TextView) ?: return
        val data = location.tag.toPlaceWithMetaPair() ?: return

        val place = data.first
        val theme = data.second ?: ResultMetaLocationSelectorFragment.CONTRAST

        val themesVariants = ResultMetaLocationSelectorFragment.values()
        val themesCount = themesVariants.count()
        val nextThemeIndex = (theme.ordinal + ONE) % themesCount
        val nextTheme = themesVariants[nextThemeIndex]

        ItemStoryLocationStickerBinding.bind(location).apply {
            val initial = root.scaleX
            val from = initial * MIN_NOT_ROUND_MULTIPLIER

            ValueAnimator.ofFloat(from, initial)
                .setDuration(SIZE_FLICKER_ANIM_DURATION).let { animator ->
                    animator.addUpdateListener { animation ->
                        val value = animation.animatedValue as Float
                        root.scaleX = value
                        root.scaleY = value
                        root.requestLayout()
                    }
                    animator.start()
                }
            bindLocation(nextTheme, place)
        }
    }

    private fun onLocationLongClick(): Boolean {
        fun goMap() = viewModel.goGlobalToMapsDialog(fragment)
        locationRequester.requestPermissions(onSuccess = ::goMap)
        return true
    }

    private fun getLocationSticker() = binding?.photoEditorView
        ?.findViewById<TextView>(R.id.item_story_location_sticker)

    private fun ImageEditorBinding.setClickListeners() {
        photoEditorView.setOnClickListener {
            unselectText()
        }

        ivDone.setOnClickListener {
            unselectText()
        }

        btnPost.setOnClickListener {
            post()
        }

        btnPostForFriends.setOnClickListener {
            post(friends = true)
        }

        ivChangeGravity.setOnClickListener {
            unselectText(false)
            selectGravity()
        }
        ivAddText.setOnClickListener {
            unselectText()
            addTextSticker()
        }
        ivUndo.setOnClickListener {
            mPhotoEditor?.undo()
            unselectText()
        }
        ivRedo.setOnClickListener {
            unselectText()
            mPhotoEditor?.redo()
        }
        ivChangeStyle.setOnClickListener {
            unselectText(false)
            changeTextStyleClickListener()
        }
        ivChangeBackground.setOnClickListener {
            unselectText(false)
            changeBgClickListener()
        }
        addAudioSwitcher(this)

        ivSaveStory.setOnClickListener { saveStory() }

        ivAddMetaSticker.setOnClickListener {
            viewModel.goGlobalToPopupMetaStickerSelector(fragment)
        }
    }

    private fun post(friends: Boolean = false) {
        viewModel.sendStoryPublishedEvent()
        if (postJob?.isActive == true) return
        postJob = fragment.viewLifecycleOwner.lifecycleScope.launch(coroutineExceptionHandler) {
            if (searchJob?.isActive == true) {
                fragment.showToast(CoreR.string.wait_hint_search)
                searchJob?.join()
            }
            if (binding == null) return@launch
            binding?.btnPost?.isEnabled = false
            unselectText()
            mPhotoEditor?.clearHelperBox()

            val tagStickers = getTagMetaAndStickerViews()
            val hashtagStickers = getHashTagMetaAndSticker()

            val setUserTags = tagStickers.mapNotNull {
                val text = it.second.text.removePrefix("@").toString()
                getSetUsersTag().find {
                    text == it.name
                }?.userId
            }

            val editorItems = mutableListOf<EditorMetaItemDto>()

            getPublicationStickerView()?.toEditorMetaItem()?.let { editorItems.add(it) }
            getLocationMetaAndSticker()?.toEditorMetaItem()?.let { editorItems.add(it) }
            editorItems.addAll(mapTagStickersToEditorItems(tagStickers))
            editorItems.addAll(mapHashTagStickersToEditorItems(hashtagStickers))

            val metafile = if (editorItems.isNotEmpty()) {
                val stickerMeta = EditorMetaGeneralDto(editorItems)
                val metaJson = Gson().toJson(stickerMeta)
                File(
                    fragment.context?.filesDir?.path + SUFFIX_TEMP, "meta.json"
                ).apply {
                    parentFile?.mkdirs()
                    deleteOnExit()
                    bufferedWriter().use { out -> out.write(metaJson) }
                }
            } else {
                null
            }

            val result =
                done(
                    binding?.photoEditorView ?: return@launch,
                    saveStoryIntoGallery,
                    metafile,
                    setUserTags,
                    friends
                )
            if (!result)
                binding?.btnPost?.isEnabled = true
        }
    }

    private fun ImageEditorBinding.saveStory() {
        saveStoryIntoGallery = !saveStoryIntoGallery
        root.context.apply {
            if (saveStoryIntoGallery) {
                showToast(CoreR.string.story_will_be_storaged)
                ivSaveStory.setBackgroundResource(CoreR.drawable.round_dark_fullcolor_ripple)
            } else {
                showToast(CoreR.string.story_wont_be_storaged)
                ivSaveStory.setBackgroundResource(CoreR.drawable.round_dark_colorless_ripple)
            }
        }
    }

    private fun addAudioSwitcher(binding: ImageEditorBinding) {
        switchAudio?.also { switch ->
            binding.ivAudioSwitcher.setOnClickListener { switch(it as ImageView) }
        } ?: run {
            binding.ivAudioSwitcher.advVisible(null)
        }
    }

    fun resetAudioSwitcher(
        newAudioSwitcher: ((audioSwitcher: ImageView) -> Unit)? = null
    ) {
        switchAudio = newAudioSwitcher
        newAudioSwitcher?.also { switch ->
            binding?.ivAudioSwitcher?.advVisible(true)
            binding?.ivAudioSwitcher?.setOnClickListener { switch(it as ImageView) }
        } ?: run {
            binding?.ivAudioSwitcher?.advVisible(null)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun bindOnKeyboardEventSeekBarSliding(binding: ImageEditorBinding) {
        binding.root.context?.let {
            binding.textSizeSeekbar.setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> seekBarTrackingTouchNow = true
                    MotionEvent.ACTION_UP -> seekBarTrackingTouchNow = false
                }
                v.onTouchEvent(event)
            }

            KeyboardListener().setKeyboardVisibilityListener(
                fragment.activity,
                fragment.viewLifecycleOwner
            ) { keyboardVisible ->
                val from: Float
                val to: Float
                if (keyboardVisible) {
                    binding.flPostContainer.advVisible(null)
                    kotlin.runCatching {
                        binding.rvTextColorPicker.advVisible(null)
                        binding.rvTextFontPicker.advVisible(null)
                    }
                    from = seekBarInitialHeight
                    to = seekBarInitialHeight / 2
                    moveSeekBar(from, to, binding)
                    isKeyboardHidingEventActivated = false
                } else {
                    binding.flPostContainer.advVisible(true)
                    from = binding.textSizeSeekbar.y
                    to = seekBarInitialHeight

                    if (seekBarTrackingTouchNow) binding.textSizeSeekbar.setOnTouchListener { v, event ->
                        if (
                            event.action == MotionEvent.ACTION_UP &&
                            !isKeyboardHidingEventActivated
                        ) binding.textSizeSeekbar.postDelayed({
                            kotlin.runCatching {
                                moveSeekBar(from, to, binding)
                            }
                        }, 100)

                        v.onTouchEvent(event)
                    }
                }

            }
        }
    }

    private fun moveSeekBar(
        from: Float, to: Float, binding: ImageEditorBinding
    ) {
        StaticHelpers.valueAnimator(from, to, 100) {
            kotlin.runCatching {
                binding.textSizeSeekbar.y = it
            }
        }
        if (from < to) isKeyboardHidingEventActivated = true
    }

    private val fontPickerClickListener = object : FontPickerAdapter.OnColorPickerClickListener {
        override fun onFontPickerClickListener(typeface: Typeface) {
            mTxtCurrentTool?.let {
                (it.parent as? ViewGroup)?.findViewById<EditText>(
                    com.katorabian.photoeditor.R.id.edPhotoEditorText
                )?.let {
                    it.typeface = typeface
                }
                it.typeface = typeface
            }
        }
    }

    private fun changeBgClickListener() {
        binding?.rvTextColorPicker?.scrollToPosition(ZERO)
        textColorPickerAdapter.setOnColorPickerClickListener(
            TextColorPickerAdapter.Purpose.BACKGROUND, bgPickerClickListener
        )
        binding?.rvTextFontPicker?.advVisible(null)
        binding?.rvTextColorPicker?.advVisible(true)
    }

    private fun changeTextStyleClickListener() {
        binding?.rvTextFontPicker?.scrollToPosition(ZERO)
        binding?.rvTextColorPicker?.scrollToPosition(ZERO)
        textColorPickerAdapter.setOnColorPickerClickListener(
            TextColorPickerAdapter.Purpose.FONT, colorPickerClickListener
        )
        binding?.rvTextFontPicker?.advVisible(true)
        binding?.rvTextColorPicker?.advVisible(true)
    }

    private val bgPickerClickListener = object : TextColorPickerAdapter.OnColorPickerClickListener {
        override fun onColorPickerClickListener(colorCode: Int, colorBg: Drawable) {
            mTxtCurrentTool?.let {
                (it.parent as? ViewGroup)?.findViewById<EditText>(
                    com.katorabian.photoeditor.R.id.edPhotoEditorText
                )?.let {
                    it.background = colorBg
                }
                it.background = colorBg
            }
        }
    }

    private val colorPickerClickListener =
        object : TextColorPickerAdapter.OnColorPickerClickListener {
            override fun onColorPickerClickListener(colorCode: Int, colorBg: Drawable) {
                mTxtCurrentTool?.let {
                    (it.parent as? ViewGroup)?.findViewById<EditText>(
                        com.katorabian.photoeditor.R.id.edPhotoEditorText
                    )?.let {
                        it.setTextColor(colorCode)
                    }
                    it.setTextColor(colorCode)
                }
            }
        }

    private fun selectGravity() {
        binding?.rvTextFontPicker?.advVisible(null)
        binding?.rvTextColorPicker?.advVisible(null)
        mTxtCurrentTool?.apply {
            gravity = when (gravity) {
                Gravity.CENTER or Gravity.CENTER_HORIZONTAL or Gravity.CENTER_VERTICAL -> {
                    binding?.ivChangeGravity?.setImageResource(CoreR.drawable.ic_baseline_menu_right)
                    Gravity.END or Gravity.CENTER_VERTICAL
                }

                Gravity.END or Gravity.CENTER_VERTICAL -> {
                    binding?.ivChangeGravity?.setImageResource(CoreR.drawable.ic_baseline__menu_left)
                    Gravity.START or Gravity.CENTER_VERTICAL
                }

                Gravity.START or Gravity.CENTER_VERTICAL -> {
                    binding?.ivChangeGravity?.setImageResource(CoreR.drawable.ic_baseline_menu_center)
                    Gravity.CENTER_HORIZONTAL or Gravity.CENTER_VERTICAL
                }

                else -> {
                    Gravity.CENTER_HORIZONTAL or Gravity.CENTER_VERTICAL
                }
            }
        }
    }

    fun cleanBinding() {
        binding = null
    }

    private fun buildPhotoEditor(): PhotoEditor? {
        return PhotoEditor.Builder(
            fragment.context ?: return null,
            binding?.photoEditorView ?: return null
        )
            .setPinchTextScalable(true)
            .setClipSourceImage(true)
            .setDefaultTextTypeface(
                ResourcesCompat.getFont(
                    fragment.requireContext(),
                    CoreR.font.bangers_regular
                )
            )
            .setOnTextSelectCallback { selectText(this) }
            .setOnTextUnselectCallback { unselectText() }
            .also {
                it.setIsIntersectBin { x, y ->
                    binding?.apply {
                        fabBin.advVisible(true)

                        val dp16 =
                            root.resources.getDimension(CoreR.dimen.dp_16)
                        val stickerRect = Rect(
                            (x - dp16).toInt(),
                            (y - dp16).toInt(),
                            (x + dp16).toInt(),
                            (y + dp16).toInt()
                        )

                        val fabRect = Rect()
                        fabBin.getGlobalVisibleRect(fabRect)

                        return@setIsIntersectBin fabRect.intersect(stickerRect)
                    }
                    return@setIsIntersectBin false
                }
                it.setFloatingDeleteButton(binding?.fabBin)
                it.setDeleteToBin { view ->
                    binding?.fabBin?.advVisible(null)
                    /** Remove with ability to restore */ //TODO not completed
//                    (mPhotoEditor as PhotoEditorImpl).viewState.pushRedoView(view)
//                    val currentStickerGraphic = (mPhotoEditor as PhotoEditorImpl)
//                        .mGraphicManager.graphics.find {
//                            it.rootView == view
//                        }
//                    currentStickerGraphic?.graphicManager?.removeView(currentStickerGraphic)
                    /** Simple terminating view */
                    unselectText()
                    (mPhotoEditor as PhotoEditorImpl).viewState.removeAddedView(view)
                    (view.parent as? ViewGroup)?.removeView(view)
                }
            }.build().also {
                it.setOnPhotoEditorListener(this@ImageEditorHelper)
            }

    }

    private fun View.asChildOfPhotoView(): View? {
        val viewParent = (parent as? ViewGroup)
        return binding?.let {
            if (it.photoEditorView != viewParent) viewParent?.asChildOfPhotoView()
            else this
        }
    }

    private fun selectText(textView: TextView) {
        mTxtCurrentTool = textView
        (mTxtCurrentTool?.parent?.parent as? ViewGroup)?.let {

            it.findViewById<FrameLayout>(
                com.katorabian.photoeditor.R.id.view_photo_editor_text
            )?.elevation = it.resources.getDimension(CoreR.dimen.dp_8)

            val ed =
                it.findViewById<EditText>(com.katorabian.photoeditor.R.id.edPhotoEditorText)
            ed?.requestFocus()
            showKeyboardDeprecated(ed)
            binding?.textSizeSeekbar?.post {
                val frm = (mTxtCurrentTool?.parent?.parent as? FrameLayout) ?: return@post
                updateSeekBar(frm.scaleX * correctFactor, independently = true)
            }
        }
        binding?.apply {
            ivAddText.advVisible(false)
            groupTextController.advVisible(true)
            ivDone.advVisible(true)
            llOptionsControllerContainer.advVisible(null)
            groupTextController.post {
                kotlin.runCatching {
                    binding?.apply {
                        if (seekBarInitialHeight == ZERO_FLOAT) seekBarInitialHeight =
                            (root.height - textSizeSeekbar.height).toFloat() / 2
                    }
                }
            }
        }
    }

    private fun unselectText(hideTextController: Boolean = true, newText: String? = null) {
        mTxtCurrentTool?.let {
            if (it.parent is PhotoEditorView) return@let
            //В данном случае загвоздка в том, что TextView макета стикера локации,
            // является одновременно и корневой вьюхой макета
            // И когда ниже идет обращение к parent, для того чтобы найти в макете еще и EditText
            // который обычно водится у всех остальных стикеров
            // Мы проводим поиск по всему PhotoEditorView и находим ED другого стикера
            // Отсюда и эта бага с подстановкой текста из другого стикера
            //
            // Что можно сделать? Изменить строение стикера локации аналогично другим стикерам - добавить корневой ViewGroup
            // А также вынести макет как и другие простейшие стикеры, в модуль PhotoEditor и переписать управление им, через интерфейсы

            (it.parent?.parent as? ViewGroup)?.findViewById<FrameLayout>(
                com.katorabian.photoeditor.R.id.view_photo_editor_text
            )?.let {
                it.elevation =
                    it.resources.getDimension(CoreR.dimen.dp_4)
            }

            val tv = it
            val ed = (it.parent as? ViewGroup)?.findViewById<EditText>(
                com.katorabian.photoeditor.R.id.edPhotoEditorText
            )
            ed?.let { ed ->
                tv.text = newText ?: ed.text
                ed.setSafeText(newText ?: ed.text.toString())
                ed.isEnabled = true
                tv.visibility = View.VISIBLE
                ed.visibility = View.GONE
                binding?.apply {
                    pbTagsHolder.advVisible(null)
                    flTagsContainer.advVisible(null)
                }
            }
        }
        binding?.apply {
            if (hideTextController) {
                ivAddText.advVisible(true)
                groupTextController.advVisible(false)
                ivDone.advVisible(null)
                llOptionsControllerContainer.advVisible(true)
            }
            rvTextColorPicker.advVisible(null)
            rvTextFontPicker.advVisible(null)
            adapterUserTag.setNewInstance(mutableListOf())
            adapterHashTag.setNewInstance(mutableListOf())
        }

        mTxtCurrentTool?.let {
            (it.parent as? ViewGroup)?.findViewById<EditText>(
                com.katorabian.photoeditor.R.id.edPhotoEditorText
            )?.let {
                it.clearFocus()
                hideKeyboard(it)
            }

            val container = it.asChildOfPhotoView()
            if (
                it.text.isBlank() ||
                (container?.tag == ViewType.TAG && it.text.toString().equals("@")) ||
                (container?.tag == ViewType.HASH_TAG && it.text.toString().equals("#"))
//                it.text == "@" || it.text == "#"
            ) kotlin.runCatching {
                it.asChildOfPhotoView()?.let {
                    (mPhotoEditor as PhotoEditorImpl).viewState.removeAddedView(it)
                    (it.parent as? ViewGroup)?.removeView(it)

                    if (!hideTextController) {
                        binding?.apply {
                            ivAddText.advVisible(true)
                            groupTextController.advVisible(false)
                            ivDone.advVisible(null)
                            llOptionsControllerContainer.advVisible(true)
                        }
                    }
                }
            }.getOrNull()

            if (hideTextController) mTxtCurrentTool = null
        }
    }

    override fun onAddViewListener(viewType: ViewType?, numberOfAddedViews: Int) {}
    override fun onRemoveViewListener(viewType: ViewType?, numberOfAddedViews: Int) {}
    override fun onStartViewChangeListener(viewType: ViewType?) {}
    override fun onStopViewChangeListener(viewType: ViewType?) {}
    override fun onTouchScaleSourceImage(event: MotionEvent?) {
        val frm = (mTxtCurrentTool?.parent?.parent as? FrameLayout) ?: return
        updateSeekBar(frm.scaleX * correctFactor, independently = false)
    }

    override fun onEditTextChangeListener(rootView: View?, text: String?, colorCode: Int) {
        val textEditorDialogFragment = TextEditorDialogFragment.show(
            fragment.activity as? AppCompatActivity ?: return, text.toString(), colorCode
        )

        textEditorDialogFragment.setOnTextEditorListener(object :
            TextEditorDialogFragment.TextEditorListener {
            override fun onDone(inputText: String?, colorCode: Int) {
                val styleBuilder = TextStyleBuilder()
                styleBuilder.withTextColor(colorCode)
                if (rootView != null) {
                    mPhotoEditor?.editText(rootView, inputText, styleBuilder)
                }
            }
        })
    }


    private fun ItemStoryLocationStickerBinding.bindLocation(
        style: ResultMetaLocationSelectorFragment, place: Place
    ) {
        when (style) {
            ResultMetaLocationSelectorFragment.LIGHT -> {
                itemStoryLocationSticker.setBackgroundResource(CoreR.drawable.color_picker_1)
                itemStoryLocationSticker.setTextColor(
                    fragment.resources.getColor(
                        CoreR.color.app_color,
                        null
                    )
                )
            }

            ResultMetaLocationSelectorFragment.DARK -> {
                itemStoryLocationSticker.setBackgroundResource(CoreR.drawable.dark_button_colorless)
                itemStoryLocationSticker.setTextColor(
                    fragment.resources.getColor(
                        CoreR.color.white,
                        null
                    )
                )
            }

            ResultMetaLocationSelectorFragment.CONTRAST -> {
                itemStoryLocationSticker.setBackgroundResource(CoreR.drawable.color_picker_1)
                itemStoryLocationSticker.setTextColor(
                    fragment.resources.getColor(
                        CoreR.color.black,
                        null
                    )
                )
            }

            ResultMetaLocationSelectorFragment.TEXT_GRADIENT -> {
                itemStoryLocationSticker.setBackgroundResource(CoreR.drawable.color_picker_0)
                itemStoryLocationSticker.setTextColor(
                    fragment.resources.getColor(
                        CoreR.color.white,
                        null
                    )
                )
            }
        }
        updateLocationSticker(itemStoryLocationSticker, place, style)
    }

    private fun updateLocationSticker(
        locationSticker: View,
        place: Place,
        style: ResultMetaLocationSelectorFragment
    ) {
        mPhotoEditor?.editText(locationSticker, place.placeAddress, TextStyleBuilder())
        locationSticker.tag = Pair(place, style)
    }

    private fun ItemStoryEditorPostBinding.bindPost(
        playerManager: PlayerManagerForStoryEditor,
        post: PostModel,
        onContentImageReady: ((ImageView, Drawable?) -> Unit)? = null
    ) {
        tvItemLocation.advVisible(null)
        tvItemNickname.text = post.author.username
        tvItemNickname.setCompoundDrawableGradeToRight(post.author.grade)
        tvItemPostTimeAgo.text = DateHelper.timeElapsedString(
            this.root.resources, post.createdAt
        )

        tvItemPostDescription.isVisible = post.description.isNotBlank()
        tvItemPostDescription.text = post.description.trim()

        val attachment = post.attachments.findPrimaryAttachment()

        if (attachment?.isVideo == true) {
            playerManager.bindTextureViewWithVideo(
                textureView,
                Uri.parse(attachment.url),
                ScaleType.CenterCrop
            )
        }
        Glide.with(root.context).load(attachment?.url)
            .addDrawableListener(
                onSuccess = { resource, _ ->
                    mainImageDrawn = true
                    onContentImageReady?.invoke(ivChatItemPostImage, resource)
                },
                onFailure = { mainImageDrawn = false }
            ).into(ivChatItemPostImage)

        Glide.with(root.context).load(post.author.avatar)
            .addDrawableListener(
                onSuccess = { _, _ -> avatarDrawn = true },
                onFailure = { avatarDrawn = false }
            ).into(ivMessengerAvatar)

        binding?.root?.post {
            kotlin.runCatching {
                binding?.root?.measuredWidth?.let {
                    root.updateLayoutParams<ViewGroup.LayoutParams> {
                        width = it
                    }
                }
            }
        }
    }

    private fun ItemStoryEditorStoryBinding.bindStory(
        playerManager: PlayerManagerForStoryEditor,
        story: StoryModel,
        onPictureReady: ((ImageView, Drawable?) -> Unit)? = null
    ) {
        binding?.root?.post {
            kotlin.runCatching {
                binding?.root?.let {
                    root.updateLayoutParams<ViewGroup.LayoutParams> {
                        width = it.measuredWidth
                    }
                }
            }
        }

        val attachment = story.attachments
            .minBy { it.position }

        if (attachment.takeIf { it.isVideo } != null) {
            playerManager.bindTextureViewWithVideo(
                textureView,
                Uri.parse(attachment.url),
                ScaleType.CenterCrop
            )
        }

        Glide.with(root.context)
            .load(attachment.url)
            .addDrawableListener(
                onSuccess = { resource, _ ->
                    onPictureReady?.invoke(ivItemStoryImage, resource)
                },
                onFailure = {
                    onPictureReady?.invoke(ivItemStoryImage, null)
                }
            ).into(ivItemStoryImage)

        tvItemStoryTimeData.text = story.createdAt.toFullDateShortMonthDateString()
    }

    private fun Any.toPlaceWithMetaPair(): Pair<Place, ResultMetaLocationSelectorFragment?>? {
        return if (this is Pair<*, *> && first is Place) {
            first as Place to second as? ResultMetaLocationSelectorFragment
        } else null
    }

    private fun ItemStoryEditorAnnounceBinding.bindEvent(
        event: EventModel,
        onPictureReady: ((ImageView, Drawable?) -> Unit)? = null
    ) {
        tvItemAnnounceAuthor.text = event.author.username
        tvItemAnnounceAuthor.setCompoundDrawableGradeToRight(event.author.grade)
        tvItemAnnouncePeopleAmount.text = event.membersCount.toString()
        tvItemAnnounceTitle.text = event.title
        tvItemAnnounceType.text = event.categoryName
        tvItemAnnounceDate.text = event.startDate.toDateString()

        val startedAt = event.startDate.toTimeString()
        val endedAt = event.endDate?.toTimeString()
        val eventDuration = if (startedAt.isNullOrBlank() && endedAt.isNullOrBlank()) null
        else if (endedAt.isNullOrBlank()) startedAt
        else "($startedAt - $endedAt)"
        tvItemAnnounceDaytime.text = eventDuration

        Glide.with(root.context).load(event.cover)
            .addDrawableListener(
                onSuccess = { resource, _ ->
                    mainImageDrawn = true
                    onPictureReady?.invoke(ivChatItemPostImage, resource)
                },
                onFailure = { mainImageDrawn = false }
            ).into(ivChatItemPostImage)

        Glide.with(root.context).load(event.author.avatar)
            .addDrawableListener(
                onSuccess = { _, _ -> avatarDrawn = true },
                onFailure = { avatarDrawn = false }
            ).into(imgAvatar)

        binding?.root?.post {
            kotlin.runCatching {
                binding?.root?.measuredWidth?.let {
                    root.updateLayoutParams<ViewGroup.LayoutParams> {
                        width = it

                        if (findViewTreeLifecycleOwnerJob?.isActive == true) return@runCatching
                        findViewTreeLifecycleOwnerJob =
                            root.findViewTreeLifecycleOwner()?.lifecycleScope?.launch(
                                coroutineExceptionHandler
                            ) {
                                while (!mainImageDrawn || !avatarDrawn || !fragment.isResumed) {
                                    delay(20)
                                }
                                kotlin.runCatching {
                                    root.post {
                                        with(
                                            root.toBitmap(
                                                root.measuredWidth,
                                                root.measuredHeight
                                            )
                                        ) {
                                            ivScreenshot.setImageBitmap(this)
                                            ivScreenshot.advVisible(true)
                                            ivOriginal.advVisible(false)
                                        }
                                    }
                                }
                            }
                    }
                }
            }
        }
    }

    private fun getSetUsersTag(): Set<UserTag> {
        return setUserTag
    }

    companion object {
        private const val correctFactor = 10
        private const val MIN_NOT_ROUND_MULTIPLIER = 1.1F
        private const val SIZE_FLICKER_ANIM_DURATION = 120L
    }
}