package cashtycoon;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.plugin.bootstrap.*;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import io.papermc.paper.registry.*;
import io.papermc.paper.registry.data.dialog.*;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import io.papermc.paper.registry.event.RegistryEvents;
import io.papermc.paper.registry.keys.DialogKeys;
import io.papermc.paper.registry.keys.tags.DialogTagKeys;
import io.papermc.paper.tag.TagEntry;
import java.util.*;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;

/** Puts a Shop button in the pause menu. The game only lets that happen while the server starts, before worlds load. */
public final class PauseMenu implements PluginBootstrap {
    private static final TypedKey<Dialog> SHOP = DialogKeys.create(Key.key("cashtycoon", "shop"));

    @Override public void bootstrap(BootstrapContext context) {
        var events = context.getLifecycleManager();
        events.registerEventHandler(RegistryEvents.DIALOG.compose().newHandler(e -> e.registry().register(SHOP, b -> {
            List<ActionButton> buttons = new ArrayList<>();
            for (Shop.Section s : Shop.Section.values())
                buttons.add(ActionButton.builder(Component.text(s.title)).width(150)
                        .action(DialogAction.staticAction(ClickEvent.runCommand("/shop " + s.name().toLowerCase(Locale.ROOT)))).build());
            buttons.add(ActionButton.builder(Component.text("My Buildings")).width(150).action(DialogAction.staticAction(ClickEvent.runCommand("/shop mine"))).build());
            buttons.add(ActionButton.builder(Component.text("Go to My Base", NamedTextColor.AQUA)).width(150).action(DialogAction.staticAction(ClickEvent.runCommand("/tycoon home"))).build());
            buttons.add(ActionButton.builder(Component.text("Go to My Ocean Mine", NamedTextColor.AQUA)).width(150).action(DialogAction.staticAction(ClickEvent.runCommand("/tycoon ocean"))).build());
            buttons.add(ActionButton.builder(Component.text("Play Block Barons", NamedTextColor.AQUA)).width(150).action(DialogAction.staticAction(ClickEvent.runCommand("/board"))).build());
            b.base(DialogBase.builder(Component.text("Cash Tycoon Shop", NamedTextColor.GOLD))
                            .externalTitle(Component.text("Shop", NamedTextColor.GREEN))
                            .body(List.of(DialogBody.plainMessage(Component.text("Spend the cash you've collected at your base"))))
                            .build())
                    .type(DialogType.multiAction(buttons).columns(2)
                            .exitAction(ActionButton.builder(Component.text("Back to game")).width(150).build()).build());
        })));
        // The second one also opens it with the Quick Actions key (G).
        for (var tag : List.of(DialogTagKeys.PAUSE_SCREEN_ADDITIONS, DialogTagKeys.QUICK_ACTIONS))
            events.registerEventHandler(LifecycleEvents.TAGS.preFlatten(RegistryKey.DIALOG), e -> e.registrar().addToTag(tag, Set.of(TagEntry.valueEntry(SHOP))));
    }
}
