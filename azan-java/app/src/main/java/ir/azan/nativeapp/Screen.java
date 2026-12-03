package ir.azan.nativeapp;

import android.view.View;

/** A tab's content view with simple lifecycle hooks. */
public interface Screen {

    View getView();

    default void onShown() {}

    default void onHidden() {}
}
