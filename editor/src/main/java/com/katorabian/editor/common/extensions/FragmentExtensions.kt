package com.katorabian.editor.common.extensions

import android.content.Context
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import android.os.Bundle
import androidx.navigation.fragment.findNavController
import com.katorabian.editor.common.models.UiText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

fun Context.showToast(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}

fun Context.showToast(resId: Int, vararg values: String) {
    Toast.makeText(this, getString(resId, *values), Toast.LENGTH_SHORT).show()
}

fun Fragment.showToast(message: String) {
    context?.let { Toast.makeText(it, message, Toast.LENGTH_SHORT).show() }
}

fun Fragment.showToast(resId: Int, vararg values: String) {
    val ctx = context ?: activity ?: return
    Toast.makeText(ctx, ctx.getString(resId, *values), Toast.LENGTH_SHORT).show()
}

fun Fragment.showToast(uiText: UiText) {
    when (uiText) {
        is UiText.DynamicString -> showToast(uiText.value)
        is UiText.StringResource -> showToast(uiText.id)
    }
}

fun Fragment.popBackStack() {
    findNavController().popBackStack()
}

fun Fragment.popBackStack(destinationId: Int, inclusive: Boolean) {
    findNavController().popBackStack(destinationId, inclusive)
}

fun Fragment.safeNavigate(destinationId: Int, args: Bundle? = null) {
    val nav = findNavController()
    if (nav.currentDestination?.id == destinationId) return
    runCatching { nav.navigate(destinationId, args) }
}

inline fun Fragment.launchAndRepeatWithViewLifecycle(
    minActiveState: Lifecycle.State = Lifecycle.State.STARTED,
    crossinline block: suspend CoroutineScope.() -> Unit
) {
    viewLifecycleOwner.lifecycleScope.launch {
        viewLifecycleOwner.lifecycle.repeatOnLifecycle(minActiveState) {
            block()
        }
    }
}

inline fun <ViewState> Fragment.collectUiState(
    viewState: StateFlow<ViewState>,
    crossinline updateScreenState: (viewState: ViewState) -> Unit,
    minActiveState: Lifecycle.State = Lifecycle.State.STARTED
) {
    launchAndRepeatWithViewLifecycle(minActiveState) {
        viewState.collectLatest {
            updateScreenState.invoke(it)
        }
    }
}

inline fun <Result> Fragment.collectResultNavigation(
    target: Class<*>,
    crossinline action: (result: Result) -> Unit,
    minActiveState: Lifecycle.State = Lifecycle.State.STARTED,
    tag: String = ""
) {
    val key = "${target.simpleName}$tag"
    val savedStateHandle = findNavController().currentBackStackEntry?.savedStateHandle
    val stateFlow = savedStateHandle?.getStateFlow<Result?>(key, null)
    launchAndRepeatWithViewLifecycle(minActiveState) {
        stateFlow?.collect {
            if (it != null) {
                action.invoke(it)
                savedStateHandle[key] = null
            }
        }
    }
}

fun <Result> Fragment.saveResultPreviousNavigation(
    result: Result,
    key: String = this::class.java.simpleName,
    tag: String = ""
) {
    findNavController().previousBackStackEntry?.savedStateHandle?.set("$key$tag", result)
}

fun <Result> Fragment.saveResultCurrentNavigation(
    result: Result,
    key: String = this::class.java.simpleName,
    tag: String = ""
) {
    findNavController().currentBackStackEntry?.savedStateHandle?.set("$key$tag", result)
}