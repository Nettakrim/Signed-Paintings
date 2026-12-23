package com.nettakrim.signed_paintings.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.nettakrim.signed_paintings.SignedPaintingsClient;
import com.nettakrim.signed_paintings.access.AbstractSignEditScreenAccessor;
import com.nettakrim.signed_paintings.access.SignBlockEntityAccessor;
import com.nettakrim.signed_paintings.gui.*;
import com.nettakrim.signed_paintings.rendering.PaintingInfo;
import com.nettakrim.signed_paintings.rendering.SignSideInfo;
import com.nettakrim.signed_paintings.util.ImageManager;
import com.nettakrim.signed_paintings.util.SignByteMapper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.imageio.ImageIO;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Mixin(AbstractSignEditScreen.class)
public abstract class AbstractSignEditScreenMixin extends Screen implements AbstractSignEditScreenAccessor {
    @Final @Shadow
    protected SignBlockEntity sign;

    @Final @Shadow
    private SignText.Mutable text;

    @Final @Shadow
    private String[] messages;

    @Final @Shadow
    private SignTextSlot slot;

    @Final @Shadow
    private AbstractSignEditScreen.SignLineEditBox[] signLines;

    @Shadow
    @Final
    private LinearLayout content;

    @Shadow
    protected abstract int getSignTextSpacing();

    @Shadow
    protected abstract int getSignTextYOffset();

    @Unique
    private String url = null;

    @Unique
    private String data = null;

    @Unique
    private String domain = null;

    @Unique
    private StringWidget disclaimer;

    @Unique
    private AbstractWidget createButton;

    @Unique
    private List<AbstractWidget> defaultUI;

    protected AbstractSignEditScreenMixin(Component title) {
        super(title);
    }

    @WrapWithCondition(method = "extractBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
    private boolean darkenBackground(Screen instance, GuiGraphicsExtractor graphics) {
        return !isInfoCorrect() || UIHelper.isBackgroundEnabled();
    }

    @WrapOperation(method = "extractBackground", at = @At(value = "INVOKE", target = "Lorg/joml/Matrix3x2fStack;translate(FF)Lorg/joml/Matrix3x2f;"))
    private Matrix3x2f translateForRender(Matrix3x2fStack instance, float x, float y, Operation<Matrix3x2f> original, @Share("correct")LocalBooleanRef isCorrect){
        if (isInfoCorrect()) {
            float offset = 0f;
            //noinspection ConstantValue,EqualsBetweenInconvertibleTypes
            if (this.getClass().equals(SignEditScreen.class)) {
                offset = sign.getBlockState().getBlock() instanceof StandingSignBlock ? -16.0f : -4.0f;
            }
            // 97.5 is centered, but it looks a bit weird, deliberately offcentering it ends up looking better
            original.call(instance, 86f, 50.0f + offset);
            instance.scale(0.5f, 0.5f);
            instance.pushMatrix();
            isCorrect.set(true);
        } else {
            original.call(instance, x, y);
        }
        return instance;
    }

    // text being moved to edit boxes caused too many issues (hard to move, messed up dragging input sliders), so instead im just rendering static text
    // TODO: fix properly?
    @Inject(method = "extractBackground", at = @At(value = "INVOKE", target = "Lorg/joml/Matrix3x2fStack;popMatrix()Lorg/joml/Matrix3x2fStack;"))
    private void drawTranslatedText(GuiGraphicsExtractor graphics, CallbackInfo ci, @Share("correct")LocalBooleanRef isCorrect) {
        if (isCorrect.get()) {
            graphics.pose().popMatrix();
            for (int i = 0; i < signLines.length; i++) {
                graphics.textRenderer().accept(TextAlignment.CENTER, 0, i * getSignTextSpacing() - 20 + getSignTextYOffset(), Component.literal(messages[i]).withColor(0).withoutShadow());
            }
        }
    }

    @Unique
    private PaintingInfo getInfo() {
        SignBlockEntityAccessor signAccessor = (SignBlockEntityAccessor) sign;
        return slot == SignTextSlot.FRONT ? signAccessor.signedPaintings$getFrontPaintingInfo() : signAccessor.signedPaintings$getBackPaintingInfo();
    }

    @Unique
    private boolean isInfoCorrect() {
        PaintingInfo info = getInfo();
        return info != null && info.isReady();
    }

    @Inject(at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractSignEditScreen;repositionElements()V"), method = "init")
    private void onInit(CallbackInfo ci) {
        if (!this.children().isEmpty()) {
            defaultUI = new ArrayList<>();
            for (GuiEventListener guiEventListener : this.children()) {
                if (guiEventListener instanceof AbstractWidget abstractWidget) {
                    defaultUI.add(abstractWidget);
                }
            }
        }

        UIHelper.init(slot == SignTextSlot.FRONT, this, (SignBlockEntityAccessor) sign);
        ArrayList<AbstractWidget> uiButtons = UIHelper.getButtons();
        for (AbstractWidget widget : uiButtons) {
            addRenderableWidget(widget);
            addWidget(widget);
        }

        disclaimer = new StringWidget(0, 0, this.width, 25, Component.empty(), font);
        disclaimer.setVisible(false);
        addRenderableWidget(disclaimer);

        createButton = Button.builder(Component.translatable(SignedPaintingsClient.MODID + ".create_prompt"), _ -> this.createPainting()).bounds(this.width / 2 - 100, 0, 200, 20).build();
        addRenderableWidget(createButton);
        addWidget(createButton);

        BackgroundClick backgroundClick = new BackgroundClick(UIHelper.getInputSliders(), width, height);
        addWidget(backgroundClick);
        UIHelper.addBackground(backgroundClick);

        boolean correct = isInfoCorrect();
        signedPaintings$setVisibility(correct);
        SignSideInfo sideInfo = ((SignBlockEntityAccessor)sign).signedPaintings$getSideInfo(slot == SignTextSlot.FRONT);
        String currentUrl = sideInfo.getUrl();
        if (correct || currentUrl.isBlank() || currentUrl.equals("https://") || currentUrl.startsWith(SignByteMapper.INITIALIZER_STRING)) {
            createButton.setVisible(false);
        } else {
            url = currentUrl;

            data = sideInfo.getData();
            data = data.substring(data.indexOf('|'));

            updateCreateButton(true);
            url = null;
        }

        if (correct) {
            UIHelper.updateUI(sideInfo);
        }
    }

    @Inject(at = @At("TAIL"), method = "repositionElements")
    private void onRepositionElements(CallbackInfo ci) {
        // TODO: reposition ui helper elements
        int y;
        if (FabricLoader.getInstance().isModLoaded("stendhal")) {
            y = this.height - 125;
        } else {
            y = this.height - (this.height / 4);
        }

        if (y < this.height/2 + this.content.getHeight() / 2 + 20 || y > this.height-30) {
            y = 44;
        }

        disclaimer.setY(y-20);
        disclaimer.setWidth(this.width);
        createButton.setX(this.width / 2 - 100);
        createButton.setY(y);
    }

    @Inject(at = @At("TAIL"), method = "<init>(Lnet/minecraft/world/level/block/entity/SignBlockEntity;Lnet/minecraft/world/level/block/entity/SignTextSlot;ZLnet/minecraft/network/chat/Component;)V")
    private void onScreenOpen(SignBlockEntity sign, SignTextSlot slot, boolean shouldFilter, Component title, CallbackInfo ci) {
        SignedPaintingsClient.currentSignEdit = new SignEditingInfo(sign, this);
    }

    @Inject(at = @At("TAIL"), method = "onDone")
    private void onScreenClose(CallbackInfo ci) {
        SignedPaintingsClient.currentSignEdit = null;
    }

    @Inject(at = @At("HEAD"), method = "keyPressed", cancellable = true)
    private void onKeyPress(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        for (InputSlider slider : UIHelper.getInputSliders()) {
            if (slider != null && slider.isFocused() && slider.keyPressed(event)) {
                cir.setReturnValue(true);
                cir.cancel();
                return;
            }
        }
    }

    @Override
    public void signedPaintings$clear(boolean setText) {
        for (int i = 0; i < messages.length; i++) {
            this.messages[i] = "";
            this.text.setLine(i, Component.literal(""));
        }
        if (setText) {
            this.sign.setText(this.text.asImmutable(), this.slot);
        }
        setCursorPos(0,0);
    }

    @Override
    public void signedPaintings$paste(String pasteString, int selectionStart, int selectionEnd, boolean setText) {
        int maxWidthPerLine = this.sign.getMaxTextLineWidth();
        Font textRenderer = SignedPaintingsClient.client.font;

        if (!pasteString.startsWith(SignByteMapper.INITIALIZER_STRING)) {
            try {
                String pasteURL = SignedPaintingsClient.imageManager.applyURLInferences(pasteString);
                String pasteData = null;

                int dataIndex = pasteURL.indexOf('|');
                if (dataIndex >= 0) {
                    pasteData = pasteURL.substring(dataIndex);
                    pasteURL = pasteURL.substring(0, dataIndex);
                }

                if (ImageManager.isValid(pasteURL)) {
                    url = pasteURL;
                    if (url.startsWith("https://images-ext-1.discordapp.net/external/")) {
                        url = URLDecoder.decode(url.substring(url.substring(45).indexOf('/') + 46).replaceFirst("/", "://"), StandardCharsets.UTF_8);
                    }
                    data = pasteData;

                    updateCreateButton(false);
                }
            } catch (Exception e) {
                SignedPaintingsClient.info("Error detecting \"" + pasteString + "\" as a url: " + e.getMessage(), true);
            }
        }

        String[] newMessages = new String[messages.length];
        System.arraycopy(messages, 0, newMessages, 0, messages.length);

        int line = getCurrentLine();

        selectionStart = Math.clamp(selectionStart, 0, newMessages[line].length());
        selectionEnd = Math.clamp(selectionEnd, 0, newMessages[line].length());
        if (selectionStart > selectionEnd) {
            int temp = selectionEnd;
            selectionEnd = selectionStart;
            selectionStart = temp;
        }

        pasteString = ChatFormatting.stripFormatting(pasteString);

        newMessages[line] = newMessages[line].substring(0, selectionStart) + pasteString + newMessages[line].substring(selectionEnd);
        int currentWidth = textRenderer.width(newMessages[line]);
        int cursor = selectionStart + pasteString.length();

        if (currentWidth < maxWidthPerLine) {
            signLines[line].setValue(newMessages[line]);
            setCursorPos(line, cursor);
            return;
        }

        int cursorRow = line;

        while (true) {
            String lineText = newMessages[line];
            int index = SignedPaintingsClient.getMaxFittingIndex(lineText, maxWidthPerLine, textRenderer);
            newMessages[line] = lineText.substring(0, index);
            if (line == messages.length - 1 || lineText.length() <= index) {
                break;
            }
            if (line == cursorRow && cursor > index) {
                cursorRow++;
                cursor -= index;
            }
            line++;
            newMessages[line] = lineText.substring(index) + newMessages[line];
        }
        cursor = Math.clamp(cursor, 0, newMessages[cursorRow].length());

        for (int i = 0; i < messages.length; i++) {
            signLines[i].setValue(newMessages[i]);
            this.text.setLine(i, Component.literal(this.messages[i]));
        }

        if (setText) {
            this.sign.setText(this.text.asImmutable(), this.slot);
        }

        setCursorPos(cursorRow, cursor);
    }

    @Unique
    private void setCursorPos(int line, int cursor) {
        setFocused(signLines[line]);
        signLines[line].moveCursorTo(cursor, false);
    }

    @Unique
    private int getCurrentLine() {
        for (int i = 0; i < signLines.length; i++) {
            if (signLines[i].isFocused()) {
                return i;
            }
        }
        return 0;
    }

    @Unique
    private void updateCreateButton(boolean isExisting) {
        // stendhal compat
        if (createButton == null) {
            onInit(null);
        }

        int start = url.indexOf('/')+2;
        domain = url.substring(0, url.substring(start).indexOf('/')+start+1);
        boolean blocked = SignedPaintingsClient.imageManager.domainBlocked(domain);

        String key = blocked ? (isExisting ? ".trust" : ".create_trust") : ".create";
        createButton.setMessage(Component.translatable(SignedPaintingsClient.MODID + key));
        createButton.setTooltip(Tooltip.create(Component.translatable(SignedPaintingsClient.MODID + key+"_info", domain.substring(start, domain.length()-1), Component.translatable(SignedPaintingsClient.MODID + ".trust_disclaimer"))));
        createButton.setVisible(true);

        if (url.startsWith("https://media.discordapp.net")) {
            url = url.replace("format=webp", "format=png");
            activateDisclaimer(Component.translatable(SignedPaintingsClient.MODID+".disclaimer.discord"));
            return;
        }

        URI uri = URI.create(url);
        String path = uri.getPath();
        int i = Math.max(path.lastIndexOf('.'), path.lastIndexOf('@'));

        if (i == -1) {
            activateDisclaimer(Component.translatable(SignedPaintingsClient.MODID + ".disclaimer.image_address"));
            return;
        }

        String format = path.substring(i+1);

        for (String supported : ImageIO.getReaderFormatNames()) {
            if (supported.equals(format)) {
                return;
            }
        }

        activateDisclaimer(Component.translatable(SignedPaintingsClient.MODID + ".disclaimer.format", format));
    }

    @Unique
    private void activateDisclaimer(Component text) {
        disclaimer.setMessage(text);
        disclaimer.setVisible(true);
        disclaimer.setX((width - disclaimer.getWidth()) / 2);
    }

    @Unique
    private void createPainting() {
        SignedPaintingsClient.imageManager.trustDomain(domain);
        SignedPaintingsClient.imageManager.blockPromptedDomains.remove(domain);
        createButton.setVisible(false);
        disclaimer.setVisible(false);

        if (url == null) return;

        url = SignedPaintingsClient.imageManager.getShortestURLInference(url);
        if (data != null) {
            url += data;
        }

        signedPaintings$clear(false);
        signedPaintings$paste(SignByteMapper.INITIALIZER_STRING + SignByteMapper.encode(url), 0, 0, false);

        SignSideInfo info = ((SignBlockEntityAccessor) this.sign).signedPaintings$getSideInfo(this.slot == SignTextSlot.FRONT);
        info.loadPainting(this.slot == SignTextSlot.FRONT, this.sign, true);

        url = null;
    }

    @Override
    public void signedPaintings$setVisibility(boolean to) {
        for (AbstractWidget abstractWidget : UIHelper.getButtons()) {
            abstractWidget.setVisible(to);
        }

        for (AbstractWidget abstractWidget : defaultUI) {
            abstractWidget.setVisible(!to);
        }

        // TODO: 26.4 check stendhal
        // stendhal compat
        if (createButton == null) {
            onInit(null);
            return;
        }

        // litematica sets text before the edit screen appears when touching a sign in a schematic
        // doing nothing here causes everything to break moments later
        // just force closing the screen stops this
        // TODO: 26.4 update, and or fix it properly
        //Minecraft.getInstance().schedule(() -> Minecraft.getInstance().setScreenAndShow(null));
        //signField = new TextFieldHelper(() -> "", (s) -> {}, () -> "", (s) -> {}, (s) -> true);
        //onInit(null);
    }

    @Override
    public void signedPaintings$initSliders(SignSideInfo info) {
        UIHelper.updateUI(info);
    }

    @Override
    public String signedPaintings$getText() {
        StringBuilder s = new StringBuilder();
        for (String message : messages) {
            s.append(message);
        }
        return s.toString();
    }

    @Override
    public int signedPaintings$internalRenderState() {
        if (!isInfoCorrect()) {
            return 0;
        }
        return sign.getBlockState().getBlock() instanceof StandingSignBlock ? -16 : -4;
    }
}