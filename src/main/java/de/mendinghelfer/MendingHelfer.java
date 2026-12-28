package de.mendinghelfer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

public class MendingHelfer implements ClientModInitializer {
    // Eine Flasche gibt 3-11 XP (Schnitt 7), 1 XP repariert 2 Haltbarkeit
    private static final int PRO_FLASCHE = 14;
    private static final EquipmentSlot[] SLOTS = {
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final String[] NAMEN = {"Helm", "Brust", "Hose", "Schuhe"};

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) ->
            dispatcher.register(ClientCommandManager.literal("mend").executes(context -> {
                rechnen(context.getSource());
                return 1;
            })));
    }

    private static boolean hatReparatur(ItemStack stack) {
        for (Holder<Enchantment> e : stack.getEnchantments().keySet()) {
            if (e.is(Enchantments.MENDING)) return true;
        }
        return false;
    }

    private static void rechnen(FabricClientCommandSource source) {
        Player player = source.getPlayer();
        Inventory inventar = player.getInventory();

        int flaschen = 0;
        for (int i = 0; i < inventar.getContainerSize(); i++) {
            ItemStack stack = inventar.getItem(i);
            if (stack.is(Items.EXPERIENCE_BOTTLE)) flaschen += stack.getCount();
        }

        int[] max = new int[4];
        int[] schaden = new int[4];
        int[] rest = new int[4];
        int[] anteil = new int[4];
        int gesamt = 0;
        for (int i = 0; i < 4; i++) {
            ItemStack stack = player.getItemBySlot(SLOTS[i]);
            if (!stack.isDamageableItem() || !hatReparatur(stack)) continue;
            max[i] = stack.getMaxDamage();
            schaden[i] = stack.getDamageValue();
            rest[i] = schaden[i];
            gesamt += (schaden[i] + PRO_FLASCHE - 1) / PRO_FLASCHE;
        }

        // Jede Flasche geht an das Teil, das prozentual am kaputtesten ist
        for (int n = 0; n < flaschen; n++) {
            int ziel = -1;
            double schlechtester = 0;
            for (int i = 0; i < 4; i++) {
                if (rest[i] <= 0) continue;
                double kaputt = (double) rest[i] / max[i];
                if (kaputt > schlechtester) {
                    schlechtester = kaputt;
                    ziel = i;
                }
            }
            if (ziel < 0) break;
            anteil[ziel]++;
            rest[ziel] -= PRO_FLASCHE;
        }

        zeile(source, "=== Mending-Helfer ===", ChatFormatting.GOLD);
        zeile(source, "Flaschen im Inventar: " + flaschen, ChatFormatting.AQUA);
        for (int i = 0; i < 4; i++) {
            if (max[i] == 0) {
                zeile(source, NAMEN[i] + ": kein Teil mit Reparatur", ChatFormatting.DARK_GRAY);
            } else if (schaden[i] == 0) {
                zeile(source, NAMEN[i] + ": voll", ChatFormatting.GREEN);
            } else {
                int bisVoll = (schaden[i] + PRO_FLASCHE - 1) / PRO_FLASCHE;
                zeile(source, NAMEN[i] + ": " + anteil[i] + " Flaschen (voll mit ca. " + bisVoll
                    + ", Schaden " + schaden[i] + ")", ChatFormatting.YELLOW);
            }
        }
        if (gesamt > flaschen) {
            zeile(source, "Für alles voll fehlen ca. " + (gesamt - flaschen) + " Flaschen", ChatFormatting.RED);
        }
        if (gesamt > 0) {
            zeile(source, "Trage beim Werfen nur das Teil, das gerade dran ist. Danach erneut /mend", ChatFormatting.GRAY);
        }
    }

    private static void zeile(FabricClientCommandSource source, String text, ChatFormatting farbe) {
        source.sendFeedback(Component.literal(text).withStyle(farbe));
    }
}
