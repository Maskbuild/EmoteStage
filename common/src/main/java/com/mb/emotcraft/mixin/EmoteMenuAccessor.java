package com.mb.emotcraft.mixin;

import io.github.kosmx.emotes.executor.dataTypes.screen.widgets.ITextInputWidget;
import io.github.kosmx.emotes.main.screen.EmoteMenu;
import io.github.kosmx.emotes.main.screen.widget.IEmoteListWidgetHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = EmoteMenu.class, remap = false)
public interface EmoteMenuAccessor {

    @Accessor(value = "emoteList", remap = false)
    IEmoteListWidgetHelper<?, ?> mb$getEmoteList();

    @Accessor(value = "searchBox", remap = false)
    ITextInputWidget<?, ?> mb$getSearchBox();

    @Accessor(value = "save", remap = false)
    void mb$setSave(boolean save);

    @Accessor(value = "keyBoundEmotes", remap = false)
    void mb$setKeyBoundEmotes(int count);

    @Invoker(value = "updateKeyText", remap = false)
    void mb$updateKeyText();

    @Invoker(value = "activateKey", remap = false)
    void mb$activateKey();
}
