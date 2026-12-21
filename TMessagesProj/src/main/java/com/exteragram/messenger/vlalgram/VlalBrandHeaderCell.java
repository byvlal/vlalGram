package com.exteragram.messenger.vlalgram;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.content.pm.PackageInfoCompat;

import com.exteragram.messenger.preferences.components.CustomPreferenceCell;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;

/** Объединённый хедер настроек exteraGram × vlalGram с двумя иконками. */
public class VlalBrandHeaderCell extends LinearLayout implements CustomPreferenceCell {

    public VlalBrandHeaderCell(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER);

        LinearLayout icons = new LinearLayout(context);
        icons.setOrientation(HORIZONTAL);
        icons.setGravity(Gravity.CENTER);
        icons.addView(createIcon(context, R.drawable.ic_foreground), LayoutHelper.createLinear(60, 60, Gravity.CENTER));
        TextView cross = new TextView(context);
        cross.setText("×");
        cross.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 26);
        cross.setTypeface(AndroidUtilities.bold());
        cross.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        icons.addView(cross, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER, 6, 0, 6, 4));
        icons.addView(createIcon(context, R.drawable.ic_vlal_foreground), LayoutHelper.createLinear(60, 60, Gravity.CENTER));
        addView(icons, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER | Gravity.TOP, 0, 24, 0, 0));

        TextView title = new TextView(context);
        title.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        title.setTypeface(AndroidUtilities.bold());
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 19);
        title.setText(LocaleController.getString(R.string.VlalBrandTitle));
        title.setSingleLine(true);
        title.setGravity(Gravity.CENTER);
        addView(title, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER | Gravity.TOP, 40, 14, 40, 0));

        TextView subtitle = new TextView(context);
        subtitle.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        subtitle.setTypeface(AndroidUtilities.bold());
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        String version = BuildVars.BUILD_VERSION_STRING;
        try {
            PackageInfo info = ApplicationLoader.applicationContext.getPackageManager()
                    .getPackageInfo(ApplicationLoader.applicationContext.getPackageName(), 0);
            version += " (" + PackageInfoCompat.getLongVersionCode(info) + ")";
        } catch (PackageManager.NameNotFoundException ignore) {
        }
        subtitle.setText(version);
        subtitle.setGravity(Gravity.CENTER);
        addView(subtitle, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER | Gravity.TOP, 40, 2, 40, 26));
    }

    private ImageView createIcon(Context context, int res) {
        ImageView imageView = new ImageView(context);
        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        imageView.setImageResource(res);
        return imageView;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
    }

    @Override
    public boolean isSameCell(@Nullable Object object) {
        return this == object;
    }
}
