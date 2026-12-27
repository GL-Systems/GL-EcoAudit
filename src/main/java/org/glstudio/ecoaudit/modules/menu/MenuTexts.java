package org.glstudio.ecoaudit.modules.menu;

import org.bukkit.command.CommandSender;
import org.glstudio.ecoaudit.GEcoAudit;
import org.glstudio.nexus.modules.menu.placeholder.Placeholders;
import org.glstudio.nexus.utils.CC;

/**
 * Texts of the language files rendered as legacy strings for item names and lore, in the viewer's language.
 */
final class MenuTexts {

    private MenuTexts() {
    }

    static String text(GEcoAudit plugin, CommandSender viewer, String key, Object... pairs) {
        return CC.t(Placeholders.apply(plugin.getMessages().raw(viewer, key, ""), pairs));
    }
}
