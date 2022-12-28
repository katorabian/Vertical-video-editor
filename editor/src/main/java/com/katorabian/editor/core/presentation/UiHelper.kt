package com.katorabian.editor.core.helpers

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.content.res.TypedArray
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.text.Spannable
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.util.Log
import android.util.TypedValue
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentTransaction
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.RecyclerView
import com.ahmadhamwi.tabsync.TabbedListMediator
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.CustomViewTarget
import com.bumptech.glide.request.target.Target
import com.bumptech.glide.request.transition.Transition
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.tabs.TabLayout
import com.katorabian.editor.BuildConfig
import com.katorabian.editor.NavGraphDirections
import com.katorabian.editor.R
import com.katorabian.editor.app.TAG
import com.katorabian.editor.common.presentation.component.NonScrollingTextView
import com.katorabian.editor.common.presentation.component.spanHelper.LinkClickHandler
import com.katorabian.editor.data.model.AttachmentModel
import com.katorabian.editor.model.entity.enums.ShareType
import com.katorabian.editor.core.helpers.PresentationHelpers.safeNavigate
import com.katorabian.editor.base.presentation.viewModel.SystemViewModel
import com.katorabian.editor.data.model.AnnounceItemModel
import com.katorabian.editor.model.entity.enums.GeneralAppTheme
import com.yandex.metrica.YandexMetrica
import jp.wasabeef.blurry.Blurry
import kotlinx.coroutines.launch
import kotlin.math.abs


object UiHelper {

    fun Resources.dip(value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value, displayMetrics
    ).toInt()

    fun hideKeyboard(view: View) {
        kotlin.runCatching {
            val imm: InputMethodManager =
                view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(view.windowToken, 0)
        }
        view.clearFocus()
    }

    fun showKeyboard(view: View) {
        view.requestFocus()
        val imm: InputMethodManager =
            view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(view, InputMethodManager.SHOW_FORCED)
    }

    fun FragmentTransaction.setPrettyAnimations() = setCustomAnimations(
        R.anim.enter, R.anim.exit, R.anim.pop_enter, R.anim.pop_exit
    )

    fun View.dialogRoundedReflectedWithCurrentTheme(systemViewModel: SystemViewModel) = apply {
        when (systemViewModel.getSelectedTheme()) {
            R.style.Theme_editor_Custom -> setBackgroundResource(R.drawable.dialog_rounded_bt)
            R.style.Theme_editor_Light -> setBackgroundResource(R.drawable.dialog_rounded_wt)
            R.style.Theme_editor_Dark -> setBackgroundResource(R.drawable.dialog_rounded_bt)
        }
    }

    fun View.advVisible(_visibility: Boolean?) {
        visibility = if (_visibility == true) View.VISIBLE
        else if (_visibility == false) View.INVISIBLE
        else View.GONE
    }

    fun View.simpleVisible(visibility: Boolean) {
        this.visibility = if (visibility) View.VISIBLE else View.GONE
    }

    fun View.advAlphaVisible(_visibility: Boolean) {
        alpha = if (_visibility) 1F else 0F
    }

    fun View.advClickable(activate: Boolean) {
        isClickable = activate
        isFocusable = activate
    }

    fun <U, F : Activity> ImageView.loadPic(
        fragment: F? = null, uri: U, @DrawableRes placeHolderId: Int
    ) {
        Glide.with(fragment ?: context).load(
            when (uri) {
                is Uri -> uri
                else -> "${BuildConfig.editor_BASE_URL_DOMAIN}$uri"
            }
        ).placeholder(placeHolderId).into(this)
    }

    fun ImageView.loadPic(bitmap: Bitmap?) {
        Glide.with(context).load(bitmap).into(this)
    }

    fun ImageView.loadPic(drawable: Drawable?) {
        Glide.with(context).load(drawable).into(this)
    }

    fun <F : Activity> ImageView.loadPicWithResId(
        fragment: F? = null, @DrawableRes resPic: Int, @DrawableRes placeHolderId: Int?
    ) {
        Glide.with(fragment ?: context).load(resPic).apply {
            placeHolderId?.let { placeholder(it) }
        }.into(this)
    }

    fun <F : Activity> ImageView.loadPicWithBaseUrl(
        fragment: F? = null,
        url: String?,
        @DrawableRes placeHolderId: Int? = null,
        onError: (ImageView.() -> Unit)? = null,
        cornersRadius: Int = 0,
        cacheStrategy: DiskCacheStrategy = DiskCacheStrategy.ALL
    ) {
        val glideBuilder =
            Glide.with(fragment ?: context).load(url.toString()).diskCacheStrategy(cacheStrategy)
                .listener(object : RequestListener<Drawable> {
                    override fun onLoadFailed(
                        e: GlideException?,
                        model: Any?,
                        target: Target<Drawable>?,
                        isFirstResource: Boolean
                    ): Boolean {
                        Log.d(
                            TAG,
                            "Glide loading exception." + "\nContext: $fragment" + "\nPicUrl: $url"
                        )
                        onError?.invoke(this@loadPicWithBaseUrl)
                        return false
                    }

                    override fun onResourceReady(
                        resource: Drawable?,
                        model: Any?,
                        target: Target<Drawable>?,
                        dataSource: DataSource?,
                        isFirstResource: Boolean
                    ): Boolean {
                        return false
                    }

                })


        if (cornersRadius != 0) {
            glideBuilder.transform(RoundedCorners(cornersRadius))
        }

        placeHolderId?.let {
            glideBuilder.placeholder(placeHolderId)
        }
        glideBuilder.into(this)
    }

    fun loadPicWithCustomViewTarget(
        context: Context, url: String?, viewTarget: CustomViewTarget<ImageView, Bitmap>
    ) {
        Glide.with(context).asBitmap().load(url).into(viewTarget)
    }

    fun <F : Activity> ImageView.loadPicWithBaseUrl2(
        fragment: F? = null,
        url: String?,
        @DrawableRes placeHolderId: Int? = null,
        @DrawableRes errorPlaceHolderId: Int? = null,
        cornersRadius: Int = 0
    ) {
        val glideBuilder = Glide.with(fragment ?: context).load(url.toString())

        if (cornersRadius != 0) {
            glideBuilder.transform(RoundedCorners(cornersRadius))
        }
        glideBuilder.listener(object : RequestListener<Drawable> {
            override fun onLoadFailed(
                e: GlideException?, model: Any?, target: Target<Drawable>?, isFirstResource: Boolean
            ): Boolean {
                Log.d(
                    TAG, "Glide loading exception." + "\nContext: $fragment" + "\nPicUrl: $url"
                )
                return false
            }

            override fun onResourceReady(
                resource: Drawable?,
                model: Any?,
                target: Target<Drawable>?,
                dataSource: DataSource?,
                isFirstResource: Boolean
            ): Boolean {
                return false
            }
        })
        placeHolderId?.let {
            glideBuilder.placeholder(placeHolderId)
        }
        errorPlaceHolderId?.let {
            glideBuilder.error(errorPlaceHolderId)
        }
        glideBuilder.into(this)
    }


    fun ImageView.loadPic(
        attachment: AttachmentModel?, errorPlaceHolder: TextView
    ) {
        attachment?.urlCompressed()?.let { url ->
            Glide.with(context).asBitmap().load(url)
                .into(object : CustomViewTarget<ImageView, Bitmap>(this) {
                    override fun onLoadFailed(errorDrawable: Drawable?) {
                        errorPlaceHolder.advVisible(true)
                    }

                    override fun onResourceReady(
                        resource: Bitmap, transition: Transition<in Bitmap>?
                    ) {
                        errorPlaceHolder.advVisible(null)
                        setImageBitmap(resource)
                    }

                    override fun onResourceCleared(placeholder: Drawable?) {
                        errorPlaceHolder.advVisible(null)
                        setImageDrawable(null)
                    }
                })
        }
    }

    fun ImageView.loadPics(
        bgIv: ImageView, attachment: AttachmentModel?
    ) {
        attachment?.urlCompressed()?.let { url ->
            Glide.with(context).asBitmap().load(url).addListener(object : RequestListener<Bitmap?> {
                override fun onLoadFailed(
                    e: GlideException?,
                    model: Any?,
                    target: Target<Bitmap?>?,
                    isFirstResource: Boolean
                ): Boolean {
                    bgIv.post {
                        Glide.with(bgIv.context).load(ColorDrawable(bgIv.backgroundColor()))
                            .into(bgIv)
                    }
                    return false
                }

                override fun onResourceReady(
                    resource: Bitmap?,
                    model: Any?,
                    target: Target<Bitmap?>?,
                    dataSource: DataSource?,
                    isFirstResource: Boolean
                ): Boolean {
                    resource?.let {
                        Glide.with(context).load(it).into(this@loadPics)
                        Blurry.with(bgIv.context).from(it).into(bgIv)
                    }
                    return false
                }
            }).preload()
        }
    }

    fun loadPics(
        mainIv: ImageView, bgIv: ImageView, imageUrl: String?
    ) {
        Glide.with(mainIv.context).load(imageUrl?.removeSuffix("_cover"))
            .placeholder(mainIv.drawable).into(mainIv)
        Glide.with(bgIv.context).asBitmap().load(imageUrl).placeholder(bgIv.drawable)
            .addListener(object : RequestListener<Bitmap?> {
                override fun onLoadFailed(
                    e: GlideException?,
                    model: Any?,
                    target: Target<Bitmap?>?,
                    isFirstResource: Boolean
                ): Boolean {
                    bgIv.post {
                        val fullLink = imageUrl?.removeSuffix("_cover")
                        if (!fullLink.equals(imageUrl)) loadPics(mainIv, bgIv, fullLink)
                    }
                    return false
                }

                override fun onResourceReady(
                    resource: Bitmap?,
                    model: Any?,
                    target: Target<Bitmap?>?,
                    dataSource: DataSource?,
                    isFirstResource: Boolean
                ): Boolean {
                    resource?.let {
                        Blurry.with(bgIv.context).from(it).into(bgIv)
                    }
                    return false
                }
            }).preload()
    }

    @SuppressLint("ClickableViewAccessibility")
    fun View.setOnControllerListener(
        actionDown: () -> Unit,
        actionSwipeDown: () -> Unit,
        actionLeft: () -> Unit,
        actionRight: () -> Unit,
        actionUp: () -> Unit
    ) {
        var downX = 0f
        var upX = 0f
        var downY = 0f
        var upY = 0f
        val swipe_min_distance = 40f
        var time = System.currentTimeMillis()
        setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    time = System.currentTimeMillis()
                    actionDown()
                    return@setOnTouchListener false
                }

                MotionEvent.ACTION_UP -> {
                    upX = event.x
                    upY = event.y

                    val deltaX: Float = downX - upX
                    val deltaY: Float = downY - upY
                    if (deltaY < 0 && abs(deltaY) > swipe_min_distance) {
                        actionSwipeDown()
                        return@setOnTouchListener true
                    }
                    if (System.currentTimeMillis() - time < 200) {
                        if (upX / v.width < 0.5) {
                            actionLeft()
                            return@setOnTouchListener true
                        } else {
                            actionRight()
                            return@setOnTouchListener true
                        }
                    } else {
                        actionUp()
                        return@setOnTouchListener true
                    }
                }

                MotionEvent.ACTION_CANCEL -> {
                    upX = event.x
                    upY = event.y

                    val deltaX: Float = downX - upX
                    val deltaY: Float = downY - upY
                    if (deltaY < 0 && abs(deltaY) > swipe_min_distance) {
                        actionSwipeDown()
                        return@setOnTouchListener true
                    }
                }
            }
            false
        }
    }

    fun View.disableFocus() {
        isEnabled = false
        isEnabled = true
    }

    private fun ImageView.backgroundColor(): Int {
        val typedValue = TypedValue()
        val a: TypedArray = this.context.obtainStyledAttributes(
            typedValue.data, intArrayOf(android.R.attr.background)
        )
        val color = a.getColor(0, 0)
        a.recycle()
        return color
    }

    fun View.isIntesect(view: View): Boolean {
        val thisRect = Rect(left, top, right, bottom)
        val viewRect = Rect(view.left, view.top, view.right, view.bottom)
        return thisRect.intersect(viewRect)
    }

    @SuppressLint("ClickableViewAccessibility")
    fun TextView.addHashTagsHandling(onHashTagClicked: (String) -> Unit) {
        val findHashTag: (String, Int) -> String? = { text, from ->
            String //находим часть хештегов в обрезанной строке

            val currentString: String = text.substring(from)
            val tagPos: Int = currentString.indexOf("#")
            run cycle@{
                if (tagPos != -1) {
                    var currentPointer = tagPos + 1
                    while (currentPointer < currentString.length && currentString[currentPointer] != ' ' && currentString[currentPointer] != '\t' && currentString[currentPointer] != '\n' && currentString[currentPointer] != '#') {
                        currentPointer++
                    }
                    return@cycle currentString.substring(tagPos, currentPointer)
                } else return@cycle null
            }
        }
        val preparedOffsets: HashMap<Int, Int> =
            HashMap<Int, Int>()//1int = pos, 2int = length of hashtag
        val parseString: (String) -> SpannableString? =
            { // только тут мы задаем цвет. Логика - идем с начала строки -находим хештег, обрезаем строку от первого хештега - идем дальше до конца
                var rtn: SpannableString = SpannableString(it)
                run cycle@{
                    var leftPtr = 0
                    var forceBreak: Boolean = false
                    while (leftPtr < it.length && !forceBreak) {
                        val hashtag = findHashTag(it, leftPtr)
                        if (hashtag != null) {
                            leftPtr = it.indexOf(hashtag, leftPtr)
                            rtn.setSpan(
                                ForegroundColorSpan(
                                    ResourcesCompat.getColor(
                                        resources, R.color.hashtag_color, null
                                    )
                                ),
                                leftPtr,
                                leftPtr + hashtag.length,
                                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            preparedOffsets.put(
                                leftPtr, hashtag.length
                            )//сохраняем чтоб в будущем не парсить, 1 инт = 4 байт, в списке - 12 байт. Максимум на экране занимает до ~1кб озу
                            leftPtr += hashtag.length//to break loop if needed
                        } else forceBreak = true
                    }
                    return@cycle rtn
                }
            }
        val spannable = parseString(this.text.toString())
        this.text = spannable
        this.setOnTouchListener { p0: View, event: MotionEvent ->
            when (event.action) {
                MotionEvent.ACTION_UP -> {
                    val txtView = p0 as? TextView
                    txtView?.let {
                        val offset = txtView.getOffsetForPosition(event.x, event.y)
                        preparedOffsets.entries.firstOrNull {
                            it.component1() <= offset && it.component1() + it.component2() >= offset
                        }?.let {
                            onHashTagClicked(
                                txtView.text.substring(
                                    it.component1(), it.component1() + it.component2()
                                )
                            )
                        }
                    }
                }

                MotionEvent.ACTION_DOWN -> p0.performClick()
                else -> {}
            }
            true
        }
    }

    fun CharSequence.indexesOf(pattern: Regex): List<Pair<Int, Int>> =
        pattern.findAll(this).map { Pair(it.range.first, it.range.last) }.toList()


    @SuppressLint("ClickableViewAccessibility")
    fun NonScrollingTextView.addLinksHandling(
        clickHandler: LinkClickHandler,
        handleHashTags: Boolean = true,
        handleNicknames: Boolean = true,
        handleHyperlinks: Boolean = false,
        ellipsize: Boolean = false,
        callback: ((String) -> Unit)? = null
    ) = addLinksHandling(
        clickHandler,
        context.getColor(R.color.hashtag_color),
        Color.WHITE,
        context.getColor(R.color.bt_dark_colorless),
        handleHashTags,
        handleNicknames,
        handleHyperlinks,
        ellipsize,
        callback
    )

    private const val EMOJI_RANGES =
        "(?:[\uD83C\uDF00-\uD83D\uDDFF]|[\uD83E\uDD00-\uD83E\uDDFF]|[\uD83D\uDE00-\uD83D\uDE4F]|[\uD83D\uDE80-\uD83D\uDEFF]|[\u2600-\u26FF]\uFE0F?|[\u2700-\u27BF]\uFE0F?|\u24C2\uFE0F?|[\uD83C\uDDE6-\uD83C\uDDFF]{1,2}|[\uD83C\uDD70\uD83C\uDD71\uD83C\uDD7E\uD83C\uDD7F\uD83C\uDD8E\uD83C\uDD91-\uD83C\uDD9A]\uFE0F?|[\u0023\u002A\u0030-\u0039]\uFE0F?\u20E3|[\u2194-\u2199\u21A9-\u21AA]\uFE0F?|[\u2B05-\u2B07\u2B1B\u2B1C\u2B50\u2B55]\uFE0F?|[\u2934\u2935]\uFE0F?|[\u3030\u303D]\uFE0F?|[\u3297\u3299]\uFE0F?|[\uD83C\uDE01\uD83C\uDE02\uD83C\uDE1A\uD83C\uDE2F\uD83C\uDE32-\uD83C\uDE3A\uD83C\uDE50\uD83C\uDE51]\uFE0F?|[\u203C\u2049]\uFE0F?|[\u25AA\u25AB\u25B6\u25C0\u25FB-\u25FE]\uFE0F?|[\u00A9\u00AE]\uFE0F?|[\u2122\u2139]\uFE0F?|\uD83C\uDC04\uFE0F?|\uD83C\uDCCF\uFE0F?|[\u231A\u231B\u2328\u23CF\u23E9-\u23F3\u23F8-\u23FA]\uFE0F?)"

    @SuppressLint("ClickableViewAccessibility")
    fun NonScrollingTextView.addLinksHandling(
        clickHandler: LinkClickHandler,
        normalTextColor: Int,
        pressedTextColor: Int,
        pressedBackgroundColor: Int,
        handleHashTags: Boolean = true,
        handleNicknames: Boolean = true,
        handleHyperlinks: Boolean = false,
        ellipsize: Boolean = false,
        callback: ((String) -> Unit)? = null
    ) {
        post {
            val builder = kotlin.runCatching {
                getVisibleText()
            }.getOrDefault(text).trim().let {
                if (it.toString().replace("…", "").intern() != text.toString().trim()
                        .intern() && ellipsize && !it.endsWith('…')
                ) "$it…"
                else it
            }

            val span = Spannable.Factory.getInstance().newSpannable(builder)

            if (handleHashTags) {
                builder.indexesOf(
                    "#[А-ЯЁа-яёA-Za-z0-9(_)]{1,}[.']?[А-ЯЁа-яёA-Za-z0-9(_)]{0,}".toRegex()
                ).forEach {
                    span.setSpan(
                        object :
                            com.katorabian.editor.common.presentation.component.spanHelper.TouchableSpan(
                                normalTextColor, pressedTextColor, pressedBackgroundColor
                            ) {
                            override fun onClick(v: View) {/* дефолтная реализация */
                            }
                        }, it.first, it.second + 1, Spanned.SPAN_INCLUSIVE_INCLUSIVE
                    )
                }
            }
            if (handleNicknames) {
                builder.indexesOf(
                    "@[${EMOJI_RANGES}А-ЯЁа-яёA-Za-z0-9(_)]{1,}[.']?[${EMOJI_RANGES}А-ЯЁа-яёA-Za-z0-9(_)]{0,}".toRegex()
                ).forEach {
                    span.setSpan(
                        object :
                            com.katorabian.editor.common.presentation.component.spanHelper.TouchableSpan(
                                normalTextColor, pressedTextColor, pressedBackgroundColor
                            ) {
                            override fun onClick(v: View) {/* дефолтная реализация */
                            }
                        }, it.first, it.second + 1, Spanned.SPAN_INCLUSIVE_INCLUSIVE
                    )
                }
            }
            if (handleHyperlinks) {
                builder.indexesOf(
                    android.util.Patterns.WEB_URL.toRegex()
                ).forEach {
                    span.setSpan(
                        object :
                            com.katorabian.editor.common.presentation.component.spanHelper.TouchableSpan(
                                normalTextColor, pressedTextColor, pressedBackgroundColor
                            ) {
                            override fun onClick(v: View) {/* дефолтная реализация */
                            }
                        }, it.first, it.second + 1, Spanned.SPAN_INCLUSIVE_INCLUSIVE
                    )
                }
            }

            text = span
            movementMethod =
                com.katorabian.editor.common.presentation.component.spanHelper.LinkTouchMovementMethod(
                    clickHandler
                )
            callback?.invoke(span.toString())
        }
    }

    fun TextView.getVisibleText(): String {
        val lastLine = if (maxLines < 1 || maxLines > lineCount) lineCount else maxLines
        return if (ellipsize != null && ellipsize == TextUtils.TruncateAt.END) {
            val ellCount = layout.getEllipsisCount(lastLine - 1)
            if (ellCount > 0 && length() > ellCount) text.toString()
                .substring(0, text.length - ellCount) else text.toString()
        } else {
            val end = layout.getLineEnd(lastLine - 1)
            text.toString().substring(0, end)
        }
    }

    @ColorInt
    @SuppressLint("Recycle")
    fun Context.themeColor(
        @AttrRes themeAttrId: Int
    ): Int {
        val typedArray = obtainStyledAttributes(intArrayOf(themeAttrId))
        val color = typedArray.getColor(0, Color.MAGENTA)
        typedArray.recycle()
        return color
    }

    @ColorInt
    fun Context.getColorCompat(
        @ColorRes colorRes: Int
    ): Int {
        return this.resources.getColor(colorRes, theme)
    }

    fun Drawable.toBitmap(): Bitmap? {
        val drawable = this
        if (drawable is BitmapDrawable) {
            if (drawable.bitmap != null) {
                return drawable.bitmap
            }
        }
        val bitmap: Bitmap = if (drawable.intrinsicWidth <= 0 || drawable.intrinsicHeight <= 0) {
            Bitmap.createBitmap(
                1, 1, Bitmap.Config.ARGB_8888
            ) // Single color bitmap will be created of 1x1 pixel
        } else {
            Bitmap.createBitmap(
                drawable.intrinsicWidth, drawable.intrinsicHeight, Bitmap.Config.ARGB_8888
            )
        }
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    @ColorInt
    fun getDominantColorByUri(context: Context, imageUri: Uri): Int {
        return kotlin.runCatching {
            val bitmap: Bitmap = BitmapFactory.decodeFile(
                PathUtil.getPath(context, imageUri)
            )
            bitmap.getDominantColor()
        }.getOrDefault(Color.WHITE)
    }

    @ColorInt
    fun getDominantColorFromDrawable(imageDrawable: Drawable): Int {
        return kotlin.runCatching {
            val bitmap: Bitmap = imageDrawable.toBitmap() ?: return Color.WHITE
            bitmap.getDominantColor()
        }.getOrDefault(Color.WHITE)
    }

    @ColorInt
    fun Bitmap.getDominantColor(): Int {
        val newBitmap = Bitmap.createScaledBitmap(this, 1, 1, true)
        val color = newBitmap.getPixel(0, 0)
        newBitmap.recycle()
        return color
    }

    fun View.deleteFocus() {
        this.isEnabled = false
        this.isEnabled = true
    }

    fun RecyclerView.addItemDecorationDrawable(decoration: Int) {
        context?.let main@{ context ->
            DividerItemDecoration(context, DividerItemDecoration.VERTICAL).let {
                it.setDrawable(ContextCompat.getDrawable(context, decoration) ?: return@main)
                addItemDecoration(it)
            }
        }
    }

    fun ImageView.setImageDrawableLike(like: Boolean) {
        val drawableRes = if (like) R.drawable.ic_like_filled
        else R.drawable.ic_like
        setImageDrawable(ContextCompat.getDrawable(context, drawableRes))
    }

    fun DialogFragment.setFullScreen() {
        dialog?.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    fun DialogFragment.setWidthPercent(percentage: Int) {
        val percent = percentage.toFloat() / 100
        val dm = Resources.getSystem().displayMetrics
        val rect = dm.run { Rect(0, 0, widthPixels, heightPixels) }
        val percentWidth = rect.width() * percent
        dialog?.window?.setLayout(percentWidth.toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    fun View.startAnimateAlpha(duration: Long) {
        val animator = ValueAnimator.ofFloat(1f, 0f)
        animator.duration = duration
        animator.addUpdateListener { valueAnimator ->
            val animatedValue = valueAnimator.animatedValue as Float
            alpha = animatedValue
        }
        animator.start()
    }

    fun Context.sendSharePostIntent(usedId: String, itemId: String, shareType: ShareType) {
        val intent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(
                Intent.EXTRA_TEXT, when (shareType) {
                    ShareType.POST -> {
                        YandexMetrica.reportEvent(YandexMetricaConsts.SHARE_POST)
                        getString(
                            R.string.share_intent_text_post, "https://localhost/post/$itemId"
                        )
                    }

                    ShareType.EVENT -> {
                        getString(
                            R.string.share_intent_text_event, "https://localhost/event/$itemId"
                        )
                    }

                    ShareType.STORY -> {
                        getString(
                            R.string.share_intent_text_story, "https://localhost/post/$itemId"
                        )
                    }

                    ShareType.USER -> {
                        YandexMetrica.reportEvent(YandexMetricaConsts.SHARE_PROFILE)
                        getString(
                            R.string.share_intent_text_user, "https://localhost/$itemId"
                        )
                    }
                }
            )
            type = "text/plain"
        }

        if (intent.resolveActivity(packageManager) != null) {
            startActivity(Intent.createChooser(intent, getString(R.string.select_app)))
        }
    }

    fun ImageView.setBadgeImg(count: Int) {
        if (count > 0) {
            setImageResource(R.drawable.ic_notifications)
        } else setImageResource(R.drawable.ic_empty_notification)
    }


    fun View.toBitmap(width: Int, height: Int): Bitmap {
        val b = Bitmap.createBitmap(
            width, height, Bitmap.Config.ARGB_8888
        )
        val c = Canvas(b)
        layout(left, top, right, bottom)
        draw(c)
        return b
    }

    @Deprecated("только для редакторов сторис")
    fun View.convertToBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(
            width, height, Bitmap.Config.ARGB_8888
        )
        layout(left, top, right, bottom)
        draw(Canvas(bitmap))

        val tvContainer = parent.parent as ViewGroup
        val matrix = Matrix()
        matrix.postRotate(tvContainer.rotation)
        matrix.postScale(tvContainer.scaleX, tvContainer.scaleY)
        return Bitmap.createBitmap(
            bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
        )
    }

    fun RecyclerView.disableAnimationFlicker() {
        val currentItemAnimator = itemAnimator
        if (currentItemAnimator is DefaultItemAnimator) {
            currentItemAnimator.supportsChangeAnimations = false
        }
        itemAnimator = currentItemAnimator
    }

    fun Fragment.goProfile(getSelfUserid: suspend () -> String?, targetUserId: String) {
        // runCatching нужен если фрагмент уже находится в недопустимом жизненом цикле
        kotlin.runCatching {
            viewLifecycleOwner.lifecycleScope.launch {
                if (getSelfUserid() == targetUserId) findNavController().navigate(R.id.nav_profile)
                else {
                    val action = NavGraphDirections.actionGlobalUserFragment(targetUserId)
                    findNavController().safeNavigate(action)
                }
            }
        }
    }

    fun Window.getSoftInputMode(): Int {
        return attributes.softInputMode
    }

    fun BottomSheetDialogFragment.disableBottomSheetDragging() {
        this.dialog?.let {
            val bottomSheet =
                it.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet) as FrameLayout
            val behavior = BottomSheetBehavior.from(bottomSheet)
            behavior.isDraggable = false
        }
    }

    fun BottomSheetDialogFragment.expandDialogForFullHeight() {
        val bottomSheetDialog = dialog as BottomSheetDialog
        val parentLayout =
            bottomSheetDialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
        parentLayout?.let { it ->
            val behaviour = BottomSheetBehavior.from(it)
            val layoutParams = it.layoutParams
            layoutParams.height = WindowManager.LayoutParams.MATCH_PARENT
            it.layoutParams = layoutParams
            behaviour.state = BottomSheetBehavior.STATE_EXPANDED
        }
    }

    fun TabLayout.bindTabWithRvAndTheme(
        rv: RecyclerView,
        data: List<Any>,
        prevSelected: Int,
        theme: GeneralAppTheme
    ) {
        this.removeAllTabs()
        for (elements in data) {
            val tab = this.newTab()
            when (theme) {
                GeneralAppTheme.DARK -> {
                    ViewCompat.setBackground(
                        tab.view,
                        ResourcesCompat.getDrawable(
                            context?.resources ?: return,
                            R.drawable.ic_dot_tab_selector,
                            null
                        )
                    )
                }
                GeneralAppTheme.LIGHT -> {
                    ViewCompat.setBackground(
                        tab.view,
                        ResourcesCompat.getDrawable(
                            context?.resources ?: return,
                            R.drawable.ic_dot_tab_selector_light,
                            null
                        )
                    )
                }
            }
            this.addTab(tab)
        }
        if (data.isNotEmpty()) {
            TabbedListMediator(
                rv,
                this,
                data.indices.toList()
            ).attach()
        }
        this.clearOnTabSelectedListeners()
        this.simpleVisible(data.count() > 1)
        if (prevSelected <= data.size)
            this.selectTab(this.getTabAt(prevSelected))
    }
}