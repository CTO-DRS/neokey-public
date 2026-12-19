package com.hark.neokey;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Prototype Android view. Caller must invoke by an explicit action and discard on dismissal or editor transition. */
final class DirectionPreviewPanel {
    private DirectionPreviewPanel() { }

    static boolean eligibleBuild(Context context) {
        return "com.hark.neokey.debug".equals(context.getPackageName())
                && (context.getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0;
    }

    static View onExplicitPreview(Context context, boolean protectedInput, CharSequence selected) {
        if (protectedInput || selected == null || selected.length() > DirectionPreview.LIMIT) return null;
        String selection = selected.toString();
        DirectionPreview preview = DirectionPreview.open(false, selection);
        NumberReadback number = preview == null ? NumberReadback.open(true, false, selection) : null;
        if (preview == null && number == null) return null;
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        if (number != null) {
            add(panel, "معاينة الرقم فقط، بدون حساب أو تعديل", View.TEXT_DIRECTION_RTL);
            add(panel, number.original, View.TEXT_DIRECTION_LTR);
            add(panel, "قراءة خانة بخانة", View.TEXT_DIRECTION_RTL);
            add(panel, number.literal, View.TEXT_DIRECTION_LTR);
            if (number.ambiguousSeparator)
                add(panel, "الفاصل قد يدل على الآلاف أو الجزء العشري. لم تُحدّد قيمة.", View.TEXT_DIRECTION_RTL);
        } else {
            add(panel, "معاينة فقط. قد يعرض التطبيق المستلم النص بطريقة مختلفة.", View.TEXT_DIRECTION_RTL);
            add(panel, "من اليمين إلى اليسار (RTL)", View.TEXT_DIRECTION_RTL);
            add(panel, preview.selected, View.TEXT_DIRECTION_RTL);
            add(panel, "من اليسار إلى اليمين (LTR)", View.TEXT_DIRECTION_RTL);
            add(panel, preview.selected, View.TEXT_DIRECTION_LTR);
        }
        return panel;
    }

    private static void add(LinearLayout panel, String text, int direction) {
        TextView row = new TextView(panel.getContext());
        row.setTextDirection(direction);
        row.setTextIsSelectable(false);
        row.setSaveEnabled(false);
        row.setText(text);
        panel.addView(row);
    }
}
