package org.jellyfin.androidtv.ui.card;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewParent;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.leanback.widget.BaseCardView;

import org.jellyfin.androidtv.R;
import org.jellyfin.androidtv.databinding.ViewCardLegacyImageBinding;
import org.jellyfin.androidtv.ui.AsyncImageView;
import org.jellyfin.androidtv.ui.base.LookViews;
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem;
import org.jellyfin.androidtv.ui.itemhandling.BaseRowItem;
import org.jellyfin.androidtv.util.ContextExtensionsKt;
import org.jellyfin.androidtv.util.DateTimeExtensionsKt;
import org.jellyfin.androidtv.util.Utils;

import java.text.NumberFormat;

import timber.log.Timber;

/**
 * Modified ImageCard with no fade on the badge
 * A card view with an {@link ImageView} as its main region.
 */
public class LegacyImageCardView extends BaseCardView implements androidx.lifecycle.LifecycleObserver {
    private ViewCardLegacyImageBinding binding = ViewCardLegacyImageBinding.inflate(LayoutInflater.from(getContext()), this);
    private ImageView mBanner;
    private int BANNER_SIZE = Utils.convertDpToPixel(getContext(), 50);
    private int noIconMargin = Utils.convertDpToPixel(getContext(), 5);
    private NumberFormat nf = NumberFormat.getInstance();

    private float defaultScale = 1.0f;
    private float focusScale = 1.0f;

    // How the look of the theme shows the card (attrs.xml, cardTitleMode and on). The legacy Classic look keeps
    // the card as it always was.
    private int titleMode = LookViews.CARD_TITLE_CLASSIC;
    private boolean focusBar = false;
    private float imageRounding = 0f;
    // The focus outline of a look, drawn by the card around its picture (see dispatchDraw)
    private float ringWidth = 0f;
    private float ringGap = 0f;
    private float ringProgress = 0f;
    @Nullable
    private ValueAnimator ringAnimator = null;
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF ringRect = new RectF();

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();

        // Load scale values from resources

        // Apply default scale
        setScaleX(defaultScale);
        setScaleY(defaultScale);

        // Ensure no elevation is set after inflation
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            setElevation(0);
            setTranslationZ(0);
            setStateListAnimator(null);
        }
    }

    public LegacyImageCardView(Context context) {
        this(context, null);
    }

    public LegacyImageCardView(Context context, AttributeSet attrs) {
        this(context, attrs, androidx.leanback.R.attr.imageCardViewStyle);
    }

    public LegacyImageCardView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);

        // Initialize with default showInfo = true
        initializeCard(context, true);
    }

    public LegacyImageCardView(Context context, boolean showInfo) {
        super(context, null, androidx.leanback.R.attr.imageCardViewStyle);

        initializeCard(context, showInfo);
    }

    private void initializeCard(Context context, boolean showInfo) {
        // Completely disable all elevation animations
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            // Create a custom StateListAnimator that does nothing
            android.animation.StateListAnimator stateListAnimator = new android.animation.StateListAnimator();

            // Add a default state with no animation
            stateListAnimator.addState(new int[0], android.animation.AnimatorInflater.loadAnimator(context, android.R.animator.fade_in));

            // Apply the custom StateListAnimator
            setStateListAnimator(stateListAnimator);

            // Explicitly set elevation to 0
            setElevation(0);
            setTranslationZ(0);

            // Disable outline provider
            setOutlineProvider(null);
        }

        // Also set important for accessibility to false to prevent any elevation changes
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

        // Disable clip to padding and clip children to prevent any clipping issues
        setClipToPadding(false);
        setClipChildren(false);

        if (!showInfo) {
            setCardType(CARD_TYPE_MAIN_ONLY);
        }

        applyLookStyle(context);

        // "hack" to trigger KeyProcessor to open the menu for this item on long press
        setOnLongClickListener(v -> {
            Activity activity = ContextExtensionsKt.getActivity(getContext());
            if (activity == null) return false;
            // Make sure the view is focused so the created menu uses it as anchor
            if (!v.requestFocus()) return false;
            return activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MENU));
        });

        setForeground(null);

        // Add focus/selection listener for border
        setOnFocusChangeListener((v, hasFocus) -> {
            Timber.d("Focus changed: %s", hasFocus);
            updateCardBorder();
        });
        setFocusable(true);
        setFocusableInTouchMode(true);

        // Set click listener for selection (if needed)
        setOnClickListener(v -> {
            setSelected(!isSelected());
            Timber.d("Clicked, selected: %s", isSelected());
            updateCardBorder();
        });
    }

    /**
     * Gives the card the shape, fonts, title placement and focus of the look of the theme. Nothing changes in the
     * legacy Classic look.
     */
    private void applyLookStyle(Context context) {
        titleMode = LookViews.cardTitleMode(context);
        if (titleMode == LookViews.CARD_TITLE_CLASSIC) return;

        focusScale = LookViews.getFloat(context, R.attr.cardFocusScale, 1.0f);
        focusBar = LookViews.getBoolean(context, R.attr.cardFocusBar, false);
        imageRounding = LookViews.dimension(context, R.attr.cardImageRounding, 0f);

        // Clean text in the font of the look, without the shadow of the classic cards
        for (TextView text : new TextView[]{binding.title, binding.contentText, binding.badgeText, binding.overlayText, binding.overlayCount}) {
            text.setShadowLayer(0f, 0f, 0f, 0);
        }
        LookViews.applyTitleFont(binding.title);
        LookViews.applyTitleFont(binding.overlayText);
        LookViews.applyBodyFont(binding.contentText);
        LookViews.applyBodyFont(binding.badgeText);
        LookViews.applyBodyFont(binding.overlayCount);
        binding.unwatchedCount.setTextColor(LookViews.color(context, R.attr.primaryTextColor, 0xFFFFFFFF));
        LookViews.applyTitleFont(binding.unwatchedCount);

        if (imageRounding > 0f) {
            final float radius = imageRounding;
            binding.mainImage.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                }
            });
            binding.mainImage.setClipToOutline(true);

            // The name strip over the bottom of the picture follows its corners
            GradientDrawable strip = new GradientDrawable();
            strip.setColor(LookViews.color(context, R.attr.cardFooterBackground, 0xFF1A1A1A));
            strip.setCornerRadii(new float[]{0f, 0f, 0f, 0f, radius, radius, radius, radius});
            binding.nameOverlay.setBackground(strip);
        }

        float borderWidth = LookViews.dimension(context, R.attr.cardFocusBorderWidth, 0f);
        if (borderWidth > 0f) {
            // The outline goes around the picture instead of over it, where the rounded corners of the picture
            // would cut it. The picture keeps a margin for it, so it fits inside the card.
            ringWidth = borderWidth;
            ringGap = LookViews.dimension(context, R.attr.cardFocusBorderGap, 0f);
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(ringWidth);
            ringPaint.setColor(LookViews.color(context, R.attr.focusBorderColor, 0xFFFFFFFF));
            int space = (int) Math.ceil(ringGap + ringWidth);
            ViewGroup.MarginLayoutParams imageParams = (ViewGroup.MarginLayoutParams) binding.mainImage.getLayoutParams();
            imageParams.setMargins(space, space, space, space);
            binding.mainImage.setLayoutParams(imageParams);
            setWillNotDraw(false);
        }

        if (focusBar) {
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) binding.title.getLayoutParams();
            params.topMargin = Utils.convertDpToPixel(context, 5);
            binding.title.setLayoutParams(params);
            binding.focusBar.setVisibility(INVISIBLE);
        }

        updateLookFocus(false);
    }

    /**
     * The outline the picture of the card shows while the card has focus, or null for none.
     */
    @Nullable
    public Drawable getFocusBorder() {
        if (titleMode == LookViews.CARD_TITLE_CLASSIC) {
            return ContextCompat.getDrawable(getContext(), R.drawable.card_focused_border);
        }
        // The looks draw their outline themselves, around the picture (dispatchDraw)
        return null;
    }

    /**
     * Fades the outline of a look in or out.
     */
    private void animateRing(boolean focused) {
        if (ringWidth <= 0f) return;
        float target = focused ? 1f : 0f;
        if (ringAnimator != null) ringAnimator.cancel();
        if (!isAttachedToWindow()) {
            ringProgress = target;
            invalidate();
            return;
        }
        ringAnimator = ValueAnimator.ofFloat(ringProgress, target);
        ringAnimator.setDuration(150);
        ringAnimator.addUpdateListener(animation -> {
            ringProgress = (float) animation.getAnimatedValue();
            invalidate();
        });
        ringAnimator.start();
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        super.dispatchDraw(canvas);
        if (ringWidth <= 0f || ringProgress <= 0f) return;

        // Where the picture is in this card
        float left = binding.mainImage.getLeft();
        float top = binding.mainImage.getTop();
        ViewParent parent = binding.mainImage.getParent();
        while (parent instanceof View && parent != this) {
            View view = (View) parent;
            left += view.getLeft();
            top += view.getTop();
            parent = view.getParent();
        }

        float offset = ringGap + ringWidth / 2f;
        ringRect.set(
            left - offset,
            top - offset,
            left + binding.mainImage.getWidth() + offset,
            top + binding.mainImage.getHeight() + offset
        );
        float radius = imageRounding > 0f ? imageRounding + offset : 0f;
        int color = ringPaint.getColor();
        ringPaint.setAlpha(Math.round(Color.alpha(color) * ringProgress));
        canvas.drawRoundRect(ringRect, radius, radius, ringPaint);
        ringPaint.setColor(color);
    }

    /**
     * Shows the title of a look that only shows it under the card with focus, and the bar of a look that has one.
     */
    private void updateLookFocus(boolean focused) {
        animateRing(focused);
        if (titleMode == LookViews.CARD_TITLE_FOCUSED) {
            int visibility = focused ? VISIBLE : INVISIBLE;
            binding.title.setVisibility(visibility);
            binding.contentText.setVisibility(visibility);
            binding.badgeLayout.setVisibility(visibility);
        }
        if (focusBar) {
            binding.focusBar.setVisibility(focused ? VISIBLE : INVISIBLE);
        }
    }

    private boolean isFocusedState = false;

    @SuppressLint({"NewApi", "WrongConstant"})
    private void updateCardBorder() {
        // Always show white borders when focused or selected
        boolean shouldShowBorder = isFocused() || isSelected();

        Timber.d("Card border state - focused: %s, selected: %s, showing border: %s",
                isFocused(), isSelected(), shouldShowBorder);

        // Skip if state hasn't changed
        if (isFocusedState == shouldShowBorder) return;
        isFocusedState = shouldShowBorder;

        updateLookFocus(shouldShowBorder);

        if (shouldShowBorder) {
            // Apply border to the main image view with proper insets
            Drawable border = getFocusBorder();
            int padding = (int) getContext().getResources().getDimension(R.dimen.card_border_padding);

            // Set the border as the foreground of the main image
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                binding.mainImage.setForeground(border);
            } else {
                // For API < 23, use a different approach with padding and background
                binding.mainImage.setPadding(padding, padding, padding, padding);
                binding.mainImage.setBackground(border);
            }
        } else {
            // Remove border
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                binding.mainImage.setForeground(null);
            } else {
                binding.mainImage.setPadding(0, 0, 0, 0);
                binding.mainImage.setBackground(null);
            }
        }

        // Invalidate the view to ensure the border is redrawn
        binding.mainImage.invalidate();
    }

    @Override
    protected void onFocusChanged(boolean gainFocus, int direction, android.graphics.Rect previouslyFocusedRect) {
        // Apply scale based on focus
        if (gainFocus) {
            animate().scaleX(focusScale).scaleY(focusScale).setDuration(150).start();
        } else {
            animate().scaleX(defaultScale).scaleY(defaultScale).setDuration(150).start();
        }

        // Store current elevation
        float currentElevation = getElevation();

        // Call super
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);

        // Restore elevation to 0 and update border
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            setElevation(0);
            setTranslationZ(0);
        }

        updateCardBorder();
    }

    @Override
    public void setSelected(boolean selected) {
        // Store current state
        boolean wasSelected = isSelected();

        // Call super
        super.setSelected(selected);

        // Only update the border if the selection state actually changed
        if (wasSelected != selected) {
            updateCardBorder();
        }

        // Ensure no elevation is set and no animations are running
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            // Clear any running animations
            clearAnimation();

            // Reset elevation and translation
            setElevation(0);
            setTranslationZ(0);

            // Ensure no outline provider is set
            setOutlineProvider(null);

            // Force a redraw
            invalidateOutline();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();

        // Reset scale to default when reattached
        setScaleX(defaultScale);
        setScaleY(defaultScale);

        // Disable elevation in parent if it's a view group
        ViewParent parent = getParent();
        if (parent instanceof ViewGroup) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                ((ViewGroup) parent).setClipToPadding(false);
                ((ViewGroup) parent).setClipChildren(false);
                ((ViewGroup) parent).setElevation(0);
                ((ViewGroup) parent).setTranslationZ(0);
                ((ViewGroup) parent).setStateListAnimator(null);
            }
        }

        // Ensure no outline provider is set
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            setOutlineProvider(null);
            invalidateOutline();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        // Reset scale when detached to prevent animation issues
        setScaleX(1.0f);
        setScaleY(1.0f);
        super.onDetachedFromWindow();
    }

    @androidx.lifecycle.OnLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_RESUME)
    public void onResume() {
        // Update border state when preferences might have changed
        updateCardBorder();
    }

    public void setBanner(int bannerResource) {
        if (mBanner == null) {
            mBanner = new ImageView(getContext());
            mBanner.setLayoutParams(new ViewGroup.LayoutParams(BANNER_SIZE, BANNER_SIZE));

            ((ViewGroup) getRootView()).addView(mBanner);
        }

        mBanner.setImageResource(bannerResource);
        mBanner.setVisibility(VISIBLE);
    }

    public final AsyncImageView getMainImageView() {
        return binding.mainImage;
    }

    public void setPlayingIndicator(boolean playing) {
        if (playing) {
            // TODO use decent animation for equalizer icon
            binding.extraBadge.setBackgroundResource(R.drawable.ic_play);
            binding.extraBadge.setVisibility(VISIBLE);
        } else {
            binding.extraBadge.setBackgroundResource(R.drawable.blank10x10);
        }
    }

    public void setMainImageDimensions(int width, int height) {
        setMainImageDimensions(width, height, ImageView.ScaleType.CENTER_CROP);
    }

    public void setMainImageDimensions(int width, int height, ImageView.ScaleType scaleType) {
        ViewGroup.LayoutParams lp = binding.mainImage.getLayoutParams();
        lp.width = Math.round(width * getResources().getDisplayMetrics().density);
        lp.height = Math.round(height * getResources().getDisplayMetrics().density);
        binding.mainImage.setLayoutParams(lp);
        binding.mainImage.setScaleType(scaleType);
        if (mBanner != null) mBanner.setX(lp.width - BANNER_SIZE);
        ViewGroup.LayoutParams lp2 = binding.resumeProgress.getLayoutParams();
        lp2.width = lp.width;
        binding.resumeProgress.setLayoutParams(lp2);

        // Ensure the outline provider is updated with the new dimensions
        if (binding.mainImage.getOutlineProvider() != null) {
            binding.mainImage.invalidateOutline();
        }
    }

    public void setTitleText(CharSequence text) {
        if (binding.title == null) {
            return;
        }

        binding.title.setText(text);
        setTextMaxLines();
    }

    public void setOverlayText(String text) {
        if (getCardType() == BaseCardView.CARD_TYPE_MAIN_ONLY) {
            binding.overlayText.setText(text);
            binding.nameOverlay.setVisibility(VISIBLE);
        } else {
            binding.nameOverlay.setVisibility(GONE);
        }
    }

    public void setOverlayInfo(BaseRowItem item) {
        if (binding.overlayText == null) return;

        if (getCardType() == BaseCardView.CARD_TYPE_MAIN_ONLY && item.getShowCardInfoOverlay()) {
            switch (item.getBaseItem().getType()) {
                case PHOTO:
                    insertCardData(item.getBaseItem().getPremiereDate() != null ? DateTimeExtensionsKt.getDateFormatter(getContext()).format(item.getBaseItem().getPremiereDate()) : item.getFullName(getContext()), R.drawable.ic_camera, true);
                    break;
                case PHOTO_ALBUM:
                    insertCardData(item.getFullName(getContext()), R.drawable.ic_photos, true);
                    break;
                case VIDEO:
                    insertCardData(item.getFullName(getContext()), R.drawable.ic_movie, true);
                    break;
                case FOLDER:
                    insertCardData(item.getFullName(getContext()), R.drawable.ic_folder, true);
                    break;
                case PLAYLIST:
                case MUSIC_ARTIST:
                case PERSON:
                default:
                    binding.overlayText.setText(item.getFullName(getContext()));
                    break;
            }
            if (item instanceof BaseItemDtoBaseRowItem) {
                binding.overlayCount.setText(((BaseItemDtoBaseRowItem) item).getChildCountStr());
            } else {
                binding.overlayCount.setText(null);
            }
            binding.nameOverlay.setVisibility(VISIBLE);
        }
    }

    public void insertCardData (@Nullable String fullName, @NonNull int icon, @NonNull boolean iconVisible) {
        binding.overlayText.setText(fullName);
        if (iconVisible) {
            binding.iconImage.setImageResource(icon);
            binding.icon.setVisibility(VISIBLE);
        }
    }

    public CharSequence getTitle() {
        if (binding.title == null) {
            return null;
        }

        return binding.title.getText();
    }

    public void setContentText(CharSequence text) {
        if (binding.contentText == null) {
            return;
        }

        binding.contentText.setText(text);
        setTextMaxLines();
    }

    public CharSequence getContentText() {
        if (binding.contentText == null) {
            return null;
        }

        return binding.contentText.getText();
    }

    public void setRating(String rating) {
        if (rating != null) {
            binding.badgeText.setText(rating);
            binding.badgeText.setVisibility(VISIBLE);
        } else {
            binding.badgeText.setText("");
            binding.badgeText.setVisibility(GONE);
        }
    }

    public void setBadgeImage(Drawable drawable) {
        if (binding.extraBadge == null) {
            return;
        }

        if (drawable != null) {
            binding.extraBadge.setImageDrawable(drawable);
            binding.extraBadge.setVisibility(View.VISIBLE);
        } else {
            binding.extraBadge.setVisibility(View.GONE);
        }
    }

    @Override
    public boolean hasOverlappingRendering() {
        return false;
    }

    private void setTextMaxLines() {
        if (TextUtils.isEmpty(getTitle())) {
            binding.contentText.setMaxLines(2);
        } else {
            binding.contentText.setMaxLines(1);
        }

        if (TextUtils.isEmpty(getContentText())) {
            binding.title.setMaxLines(2);
        } else {
            binding.title.setMaxLines(1);
        }
    }

    public void clearBanner() {
        if (mBanner != null) {
            mBanner.setVisibility(GONE);
        }
    }

    public void setUnwatchedCount(int count) {
        if (count > 0) {
            binding.unwatchedCount.setText(count > 99 ? getContext().getString(R.string.watch_count_overflow) : nf.format(count));
            binding.unwatchedCount.setVisibility(VISIBLE);
            binding.checkMark.setVisibility(INVISIBLE);
            binding.watchedIndicator.setVisibility(VISIBLE);
        } else if (count == 0) {
            binding.checkMark.setVisibility(VISIBLE);
            binding.unwatchedCount.setVisibility(INVISIBLE);
            binding.watchedIndicator.setVisibility(VISIBLE);
        } else {
            binding.watchedIndicator.setVisibility(GONE);
        }
    }

    public void setProgress(int pct) {
        if (pct > 0) {
            binding.resumeProgress.setProgress(pct);
            binding.resumeProgress.setVisibility(VISIBLE);
        } else {
            binding.resumeProgress.setVisibility(GONE);
        }
    }

    public void showFavIcon(boolean show) {
        binding.favIcon.setVisibility(show ? VISIBLE : GONE);
    }

    public void setResolutionIndicator(String resolution) {
        if (resolution != null && !resolution.isEmpty()) {
            binding.resolutionText.setText(resolution);
            binding.resolutionIndicator.setVisibility(VISIBLE);
        } else {
            binding.resolutionIndicator.setVisibility(GONE);
        }
    }

    public void setAudioCodecIndicator(String codec) {
        if (codec != null && !codec.isEmpty()) {
            binding.audioCodecText.setText(codec);
            binding.audioCodecIndicator.setVisibility(VISIBLE);
        } else {
            binding.audioCodecIndicator.setVisibility(GONE);
        }
    }
}
