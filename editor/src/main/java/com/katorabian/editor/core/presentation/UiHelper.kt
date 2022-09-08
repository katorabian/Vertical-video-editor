package com.katorabian.editor.core.helpers

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.content.res.TypedArray
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.*
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.util.Log
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentTransaction
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.RecyclerView
import com.ablanco.zoomy.Zoomy
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.CustomViewTarget
import com.bumptech.glide.request.target.Target
import com.bumptech.glide.request.transition.Transition
import com.katorabian.editor.BuildConfig
import com.katorabian.editor.R
import com.katorabian.editor.data.model.AttachmentModel
import com.katorabian.editor.fragment.story_editor.PopupShowFeature
import com.katorabian.editor.fragment.story_editor.SystemViewModel
import jp.wasabeef.blurry.Blurry

object UiHelper {

    fun Resources.dip(value: Float) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        displayMetrics
    )

    // Temp feature
    fun EditText.markError(focusAlreadyRequested: Boolean): Boolean {
        foreground = ResourcesCompat.getDrawable(resources, R.drawable.ed_fg_error, null)
        if (focusAlreadyRequested) return true

        requestFocus()
        return true
    }

    fun EditText.clearError() {
        foreground = null
    }

    fun hideKeyboard(view: View) {
        val imm: InputMethodManager =
            view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }

    fun showKeyboard(view: View) {
        val imm: InputMethodManager =
            view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(view, InputMethodManager.SHOW_FORCED)
    }

    fun FragmentTransaction.setPrettyAnimations() = setCustomAnimations(
        R.anim.enter,
        R.anim.exit,
        R.anim.pop_enter,
        R.anim.pop_exit
    )

    fun View.reflectedWithCurrentTheme(systemViewModel: SystemViewModel) = apply {
        when (systemViewModel.getSelectedTheme()) {
            R.style.Theme_editor_Custom -> setBackgroundResource(R.drawable.rainbow_background)
            R.style.Theme_editor_Light -> setBackgroundResource(R.color.background_primary_light)
            R.style.Theme_editor_Dark -> setBackgroundResource(R.color.background_primary_dark)
        }
    }

    fun View.dialogRoundedReflectedWithCurrentTheme(systemViewModel: SystemViewModel) = apply {
        when (systemViewModel.getSelectedTheme()) {
            R.style.Theme_editor_Custom -> setBackgroundResource(R.drawable.dialog_rounded_bt)
            R.style.Theme_editor_Light -> setBackgroundResource(R.drawable.dialog_rounded_wt)
            R.style.Theme_editor_Dark -> setBackgroundResource(R.drawable.dialog_rounded_bt)
        }
    }

    fun View.advVisible(_visibility: Boolean?) {
        visibility =
            if (_visibility == true) View.VISIBLE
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
        fragment: F? = null,
        uri: U,
        @DrawableRes placeHolderId: Int
    ) {
        Glide
            .with(fragment ?: context)
            .load(
                when (uri) {
                    is Uri -> uri
                    else -> "${BuildConfig.editor_BASE_URL_DOMAIN}$uri"
                }
            )
            .placeholder(placeHolderId)
            .into(this)
    }

    fun ImageView.loadPic(bitmap: Bitmap?) {
        Glide
            .with(context)
            .load(bitmap)
            .into(this)
    }

    fun ImageView.loadPic(drawable: Drawable?) {
        Glide
            .with(context)
            .load(drawable)
            .into(this)
    }

    fun <F : Activity> ImageView.loadPicWithResId(
        fragment: F? = null,
        @DrawableRes resPic: Int,
        @DrawableRes placeHolderId: Int?
    ) {
        Glide
            .with(fragment ?: context)
            .load(resPic)
            .apply {
                placeHolderId?.let { placeholder(it) }
            }.into(this)
    }

    fun <F : Activity> ImageView.loadPicWithBaseUrl(
        fragment: F? = null,
        url: String?,
        @DrawableRes placeHolderId: Int? = null,
        onError: (ImageView.() -> Unit)? = null,
        cornersRadius: Int = 0
    ) {
        val glideBuilder = Glide
            .with(fragment ?: context)
            .load(url.toString())
            .listener(object : RequestListener<Drawable> {
                override fun onLoadFailed(
                    e: GlideException?, model: Any?,
                    target: Target<Drawable>?, isFirstResource: Boolean
                ): Boolean {
                    Log.e(
                        "qwe", "Glide loading exception." +
                                "\nContext: $fragment" +
                                "\nPicUrl: $url"
                    )
                    onError?.invoke(this@loadPicWithBaseUrl)
                    return false
                }

                override fun onResourceReady(
                    resource: Drawable?, model: Any?,
                    target: Target<Drawable>?, dataSource: DataSource?,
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
        context: Context,
        url: String?,
        viewTarget: CustomViewTarget<ImageView, Bitmap>
    ) {
        Glide
            .with(context)
            .asBitmap()
            .load(url)
            .into(viewTarget)
    }

    fun <F : Activity> ImageView.loadPicWithBaseUrl2(
        fragment: F? = null,
        url: String?,
        @DrawableRes placeHolderId: Int? = null,
        @DrawableRes errorPlaceHolderId: Int? = null,
        cornersRadius: Int = 0
    ) {
        val glideBuilder = Glide
            .with(fragment ?: context)
            .load(url.toString())

        if (cornersRadius != 0) {
            glideBuilder.transform(RoundedCorners(cornersRadius))
        }
        glideBuilder.listener(object : RequestListener<Drawable> {
            override fun onLoadFailed(
                e: GlideException?, model: Any?,
                target: Target<Drawable>?, isFirstResource: Boolean
            ): Boolean {
                Log.e(
                    "qwe", "Glide loading exception." +
                            "\nContext: $fragment" +
                            "\nPicUrl: $url"
                )
                return false
            }

            override fun onResourceReady(
                resource: Drawable?, model: Any?,
                target: Target<Drawable>?, dataSource: DataSource?,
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
        attachment: AttachmentModel?,
        errorPlaceHolder: TextView
    ) {
        attachment?.urlCompressed()?.let { url ->
            Glide
                .with(context)
                .asBitmap()
                .load(url)
                .into(object : CustomViewTarget<ImageView, Bitmap>(this) {
                    override fun onLoadFailed(errorDrawable: Drawable?) {
                        errorPlaceHolder.advVisible(true)
                    }

                    override fun onResourceReady(
                        resource: Bitmap,
                        transition: Transition<in Bitmap>?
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
        bgIv: ImageView,
        attachment: AttachmentModel?
    ) {
        attachment?.urlCompressed()?.let { url ->
            Glide
                .with(context)
                .asBitmap()
                .load(url)
                .addListener(
                    object : RequestListener<Bitmap?> {
                        override fun onLoadFailed(
                            e: GlideException?, model: Any?,
                            target: Target<Bitmap?>?, isFirstResource: Boolean
                        ): Boolean {
                            bgIv.post {
                                Glide
                                    .with(bgIv.context)
                                    .load(ColorDrawable(bgIv.backgroundColor()))
                                    .into(bgIv)
                            }
                            return false
                        }

                        override fun onResourceReady(
                            resource: Bitmap?, model: Any?,
                            target: Target<Bitmap?>?, dataSource: DataSource?,
                            isFirstResource: Boolean
                        ): Boolean {
                            resource?.let {
                                Glide
                                    .with(context)
                                    .load(it)
                                    .into(this@loadPics)
                                Blurry
                                    .with(bgIv.context)
                                    .from(it)
                                    .into(bgIv)
                            }
                            return false
                        }
                    }
                ).preload()
        }
    }

    private fun ImageView.backgroundColor(): Int {
        val typedValue = TypedValue()
        val a: TypedArray =
            this.context.obtainStyledAttributes(
                typedValue.data,
                intArrayOf(android.R.attr.background)
            )
        val color = a.getColor(0, 0)
        a.recycle()
        return color
    }

    fun View.addZooming() = Zoomy.Builder(context as AppCompatActivity).target(this).register()
    fun View.addDoubleTapListener(onDt: () -> Unit) =
        Zoomy.Builder(this.context as AppCompatActivity)
            .target(this)
            .doubleTapListener { onDt() }
            .register()

    fun View.isIntesect(view: View): Boolean {
        val thisRect = Rect(left, top, right, bottom)
        val viewRect = Rect(view.left, view.top, view.right, view.bottom)
        return thisRect.intersect(viewRect)
    }

    @SuppressLint("ClickableViewAccessibility")
    fun TextView.addHashTagsHandling(onHashTagClicked: (String) -> Unit) {
        val findHashTag: (String, Int) -> String? =
            { text, from ->
                String //находим часть хештегов в обрезанной строке

                val currentString: String = text.substring(from)
                val tagPos: Int = currentString.indexOf("#")
                run cycle@{
                    if (tagPos != -1) {
                        var currentPointer = tagPos + 1
                        while (currentPointer < currentString.length &&
                            currentString[currentPointer] != ' '
                            && currentString[currentPointer] != '\t'
                            && currentString[currentPointer] != '\n'
                            && currentString[currentPointer] != '#'
                        ) {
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
                                        resources,
                                        R.color.hashtag_color,
                                        null
                                    )
                                ),
                                leftPtr,
                                leftPtr + hashtag.length,
                                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            preparedOffsets.put(
                                leftPtr,
                                hashtag.length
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
                                    it.component1(),
                                    it.component1() + it.component2()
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
    @Suppress("DEPRECATION")
    fun Context.getColorCompat(
        @ColorRes colorRes: Int
    ): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            this.resources.getColor(colorRes, this.theme)
        } else {
            this.resources.getColor(colorRes)
        }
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

    fun Context.openLinkSmart(
        uri: String,
        marketPackage: String
    ) {
        kotlin.runCatching {
            ContextCompat.startActivity(this, createDeeplink(uri, marketPackage), null)
        }.onFailure {
            ContextCompat.startActivity(this, createDeeplink(uri), null)
        }
    }


    private fun createDeeplink(
        uri: String,
        marketPackage: String? = null
    ) = Intent(Intent.ACTION_VIEW).apply {
        data = Uri.parse(uri)
        marketPackage?.let { setPackage(it) }
    }

    fun Context.showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    fun Fragment.showToast(message: String) {
        context?.showToast(message)
    }

    fun Fragment.showToast(resId: Int, vararg values: String) {
        context?.let { context ->
            context.showToast(context.resources.getString(resId, *values))
        } ?: run {
            activity?.let { activity ->
                activity.showToast(activity.resources.getString(resId, *values))
            }
        }
    }

    fun Fragment.showToast(message: String?, elseDefault: Int) {
        message?.let {
            showToast(message)
        } ?: showToast(elseDefault)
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
        val drawableRes = if (like)
            R.drawable.ic_like_filled
        else
            R.drawable.ic_like
        setImageDrawable(ContextCompat.getDrawable(context, drawableRes))
    }

    fun DialogFragment.setFullScreen() {
        dialog?.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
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

    fun Context.sendSharePostIntent(usedId: String, postId: String) {
        val intent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(
                Intent.EXTRA_TEXT,
                getString(
                    R.string.share_intent_text,
                    "http://localhost/$usedId/feed?postId=$postId"
                )
            )
            type = "text/plain"
        }

        if (intent.resolveActivity(packageManager) != null) {
            startActivity(Intent.createChooser(intent, getString(R.string.select_app)))
        }
    }

    fun showComingSoon(fm: FragmentManager, tag: String) {
        PopupShowFeature.Instance().show(fm, tag)
    }

    fun ImageView.setBadgeImg(count: Int) {
        if (count > 0) {
            setImageResource(R.drawable.ic_notifications)
        } else setImageResource(R.drawable.ic_empty_notification)
    }

    @Deprecated("только для редакторов сторис")
    fun View.convertToBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(
            width,
            height,
            Bitmap.Config.ARGB_8888
        )
        layout(left, top, right, bottom)
        draw(Canvas(bitmap))

        val tvContainer = parent.parent as ViewGroup
        val matrix = Matrix()
        matrix.postRotate(tvContainer.rotation)
        matrix.postScale(tvContainer.scaleX, tvContainer.scaleY)
        return Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true
        )
    }
}