package com.katorabian.editor.core.helpers

import android.animation.ValueAnimator

class StaticHelpers {
    companion object {
        fun valueAnimator(
            from: Float, to: Float, duration: Long, onUpdate: (Float) -> Unit
        ): ValueAnimator {
            val animator = ValueAnimator.ofFloat(from, to)
            animator.duration = duration
            animator.addUpdateListener { onUpdate(it.animatedValue as Float) }
            animator.start()
            return animator
        }
    }
}