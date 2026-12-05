package com.gasperpintar.smokingtracker.utils

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.TimePicker
import androidx.core.view.isVisible

object ViewHelper {

    fun hideKeyboardAndClearFocus(
        view: View
    ) {
        val root = view.rootView
        val focusedView = root.findFocus() ?: view

        val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(focusedView.windowToken, 0)

        focusedView.clearFocus()
        root.isFocusableInTouchMode = true
        root.requestFocus()
    }

    @SuppressLint("DiscouragedApi")
    fun hideKeyboardToggle(
        timePicker: TimePicker
    ) {
        val toggleModeId = timePicker.resources.getIdentifier("toggle_mode", "id", "android")
        if (toggleModeId != 0) timePicker.findViewById<View>(toggleModeId)?.isVisible = false
    }

    fun Int.dp(
        context: Context
    ): Int {
        return (this * context.resources.displayMetrics.density).toInt()
    }
}