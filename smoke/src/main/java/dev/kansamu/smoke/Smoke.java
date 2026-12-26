package dev.kansamu.smoke;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

@Mod("combat_smoke")
public final class Smoke {
    public Smoke() { NeoForge.EVENT_BUS.addListener(this::started); }

    private void started(ServerStartedEvent event) {
        var server = event.getServer();
        try {
            boolean addon = ModList.get().isLoaded("pyrion_combat");
            if (addon != Boolean.getBoolean("smoke.expected")) throw new AssertionError("Unexpected addon state");
            boolean standalone = Boolean.getBoolean("smoke.standalone");
            if (standalone == ModList.get().isLoaded("pyrion") || standalone == ModList.get().isLoaded("curios"))
                throw new AssertionError("Unexpected dependency state");
            if (standalone) {
                if (server.overworld() == null) throw new AssertionError("No overworld");
                System.out.println("STANDALONE_OK addon=" + addon + " pyrion=false curios=false gameTime="
                        + server.overworld().getGameTime());
                return;
            }
            var woods = server.getLevel(ResourceKey.create(Registries.DIMENSION,
                    ResourceLocation.fromNamespaceAndPath("pyrion", "wandering_woods")));
            if (woods == null) throw new AssertionError("Missing forest");
            var cache = woods.getBlockState(new BlockPos(-81, 38, 891));
            if (!cache.toString().contains("pyrion:lossa_cache")) throw new AssertionError("Lost trial cache: " + cache);
            System.out.println("SAVE_OK addon=" + addon + " cache=" + cache + " gameTime=" + woods.getGameTime());
        } finally {
            server.halt(false);
        }
    }
}
