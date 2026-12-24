package com.nettakrim.signed_paintings.access;

import com.nettakrim.signed_paintings.rendering.SignSideInfo;

public interface AbstractSignEditScreenAccessor {
    void signedPaintings$paste(String s, int selectionStart, int selectionEnd, boolean setCursor);

    void signedPaintings$clearMessages();

    void signedPaintings$setVisibility(boolean to);

    void signedPaintings$initSliders(SignSideInfo info);

    String signedPaintings$getText();

    boolean signedPaintings$uiIsReady();
}
