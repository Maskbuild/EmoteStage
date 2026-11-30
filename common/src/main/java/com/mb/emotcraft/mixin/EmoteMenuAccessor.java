package com.mb.emotcraft.mixin;

import io.github.kosmx.emotes.main.screen.EmoteMenu;
import io.github.kosmx.emotes.main.screen.widget.IEmoteListWidgetHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = EmoteMenu.class, remap = false)
public interface EmoteMenuAccessor {

    @Accessor(value = "emoteList", remap = false)
    IEmoteListWidgetHelper<?, ?> mb$getEmoteList();
}
