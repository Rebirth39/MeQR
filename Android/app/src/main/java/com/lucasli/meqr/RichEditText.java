package com.lucasli.meqr;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.EditText;

/**
 * EditText that reports selection changes on every API level.
 *
 * <p>{@code TextView.OnSelectionChangedListener} only exists on API 29+, while the
 * app supports API 26. The rich-text toolbar needs the callback to keep B/I/U,
 * colour and size state in sync with the caret/selection.</p>
 */
final class RichEditText extends EditText {

    private Runnable selectionChanged;

    RichEditText(Context context) {
        super(context);
    }

    RichEditText(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    void setSelectionChangedListener(Runnable listener) {
        selectionChanged = listener;
    }

    @Override
    protected void onSelectionChanged(int selStart, int selEnd) {
        super.onSelectionChanged(selStart, selEnd);
        if (selectionChanged != null) selectionChanged.run();
    }
}
