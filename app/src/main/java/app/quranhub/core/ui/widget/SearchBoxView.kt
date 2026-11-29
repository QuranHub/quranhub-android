package app.quranhub.core.ui.widget

import android.content.Context
import android.graphics.drawable.Drawable
import android.os.Parcel
import android.os.Parcelable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.AttributeSet
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageButton
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import app.quranhub.R

/**
 * Shared search / filter field used on the Search screen and other list screens.
 *
 * Optional [showClearButton] matches the Search screen's clear control (hidden while
 * the query is empty, without collapsing the field). An IME submit callback is
 * available via [setOnQuerySubmitListener] but is unused unless a caller sets
 * `android:imeOptions` and a listener — existing screens keep their current IME behavior.
 */
class SearchBoxView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    private val queryEditText: EditText
    private val clearButton: ImageButton
    private val showClearButton: Boolean
    private var queryChangeListener: ((String) -> Unit)? = null
    private var querySubmitListener: ((String) -> Unit)? = null

    var query: String
        get() = queryEditText.text.toString()
        set(value) {
            if (queryEditText.text.toString() == value) return
            queryEditText.setText(value)
            queryEditText.setSelection(queryEditText.text.length)
        }

    init {
        LayoutInflater.from(context).inflate(R.layout.view_search_box, this, true)
        queryEditText = findViewById(R.id.search_box_query)
        clearButton = findViewById(R.id.search_box_clear)

        // android:background is applied to this view by the framework before init.
        // In the default (no clear button) mode it belongs on the inner EditText,
        // so the rounded bar and its padding stay pixel-identical to the old EditText.
        val providedBackground = background

        val typedArray = context.obtainStyledAttributes(
            attrs, R.styleable.SearchBoxView, defStyleAttr, 0
        )
        showClearButton = typedArray.getBoolean(
            R.styleable.SearchBoxView_showClearButton, false
        )
        try {
            val hint = typedArray.getText(R.styleable.SearchBoxView_android_hint)
            if (hint != null) {
                queryEditText.hint = hint
            }
            if (typedArray.hasValue(R.styleable.SearchBoxView_android_textSize)) {
                queryEditText.setTextSize(
                    TypedValue.COMPLEX_UNIT_PX,
                    typedArray.getDimension(R.styleable.SearchBoxView_android_textSize, 0f)
                )
            }
            if (typedArray.hasValue(R.styleable.SearchBoxView_android_textColor)) {
                queryEditText.setTextColor(
                    typedArray.getColorStateList(R.styleable.SearchBoxView_android_textColor)
                )
            }
            if (typedArray.hasValue(R.styleable.SearchBoxView_android_textColorHint)) {
                queryEditText.setHintTextColor(
                    typedArray.getColorStateList(R.styleable.SearchBoxView_android_textColorHint)
                )
            }
            if (typedArray.hasValue(R.styleable.SearchBoxView_android_inputType)) {
                queryEditText.inputType = typedArray.getInt(
                    R.styleable.SearchBoxView_android_inputType,
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                )
            }
            if (typedArray.hasValue(R.styleable.SearchBoxView_android_drawableStart)) {
                queryEditText.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    typedArray.getDrawable(R.styleable.SearchBoxView_android_drawableStart),
                    null,
                    null,
                    null
                )
            }
            if (typedArray.hasValue(R.styleable.SearchBoxView_android_drawablePadding)) {
                queryEditText.compoundDrawablePadding = typedArray.getDimensionPixelSize(
                    R.styleable.SearchBoxView_android_drawablePadding,
                    0
                )
            }
            if (typedArray.hasValue(R.styleable.SearchBoxView_android_imeOptions)) {
                queryEditText.imeOptions = typedArray.getInt(
                    R.styleable.SearchBoxView_android_imeOptions,
                    EditorInfo.IME_NULL
                )
            }
        } finally {
            typedArray.recycle()
        }

        applyChrome(providedBackground)

        queryEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
                updateClearButtonVisibility()
                queryChangeListener?.invoke(s.toString())
            }

            override fun afterTextChanged(s: Editable) {}
        })
        clearButton.setOnClickListener { clearQuery() }
        queryEditText.setOnEditorActionListener { _, actionId, _ ->
            val listener = querySubmitListener ?: return@setOnEditorActionListener false
            if (actionId == EditorInfo.IME_ACTION_SEARCH ||
                actionId == EditorInfo.IME_ACTION_DONE ||
                actionId == EditorInfo.IME_ACTION_GO
            ) {
                listener(query)
                true
            } else {
                false
            }
        }
    }

    fun clearQuery() {
        queryEditText.text.clear()
    }

    fun setOnQueryChangeListener(listener: ((String) -> Unit)?) {
        queryChangeListener = listener
    }

    fun setOnQuerySubmitListener(listener: ((String) -> Unit)?) {
        querySubmitListener = listener
    }

    override fun onSaveInstanceState(): Parcelable {
        val savedState = SavedState(super.onSaveInstanceState())
        savedState.query = query
        savedState.selection = queryEditText.selectionStart
        return savedState
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state !is SavedState) {
            super.onRestoreInstanceState(state)
            return
        }
        super.onRestoreInstanceState(state.superState)
        val restoredQuery = state.query.orEmpty()
        if (queryEditText.text.toString() != restoredQuery) {
            queryEditText.setText(restoredQuery)
        }
        val selection = state.selection.coerceIn(0, queryEditText.text.length)
        queryEditText.setSelection(selection)
        updateClearButtonVisibility()
    }

    private fun applyChrome(providedBackground: Drawable?) {
        if (showClearButton) {
            if (providedBackground == null) {
                setBackgroundResource(R.drawable.search_bar)
            }
            // search_bar's shape padding would inset the clear button; the original
            // Search box zeroed it and used inner margins instead.
            setPadding(0, 0, 0, 0)
            queryEditText.setBackgroundResource(R.color.transparent_color)
            setMargins(queryEditText, start = dp(16), top = dp(4), bottom = dp(4))
            setMargins(clearButton, start = dp(16), end = dp(16), top = dp(4), bottom = dp(4))
            updateClearButtonVisibility()
        } else {
            setBackground(null)
            setPadding(0, 0, 0, 0)
            queryEditText.background = providedBackground
                ?: ContextCompat.getDrawable(context, R.drawable.search_bar)
            setMargins(queryEditText, start = 0, top = 0, end = 0, bottom = 0)
            clearButton.visibility = GONE
        }
    }

    private fun updateClearButtonVisibility() {
        if (!showClearButton) {
            clearButton.visibility = GONE
            return
        }
        clearButton.visibility =
            if (queryEditText.text.isEmpty()) INVISIBLE else VISIBLE
    }

    private fun setMargins(
        view: View,
        start: Int = 0,
        top: Int = 0,
        end: Int = 0,
        bottom: Int = 0
    ) {
        val layoutParams = view.layoutParams as LayoutParams
        layoutParams.marginStart = start
        layoutParams.topMargin = top
        layoutParams.marginEnd = end
        layoutParams.bottomMargin = bottom
        view.layoutParams = layoutParams
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    private class SavedState : BaseSavedState {
        var query: String? = null
        var selection: Int = 0

        constructor(superState: Parcelable?) : super(superState)

        constructor(source: Parcel) : super(source) {
            query = source.readString()
            selection = source.readInt()
        }

        override fun writeToParcel(out: Parcel, flags: Int) {
            super.writeToParcel(out, flags)
            out.writeString(query)
            out.writeInt(selection)
        }

        companion object {
            @JvmField
            val CREATOR = object : Parcelable.Creator<SavedState> {
                override fun createFromParcel(source: Parcel) = SavedState(source)
                override fun newArray(size: Int): Array<SavedState?> = arrayOfNulls(size)
            }
        }
    }
}
