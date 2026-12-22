package io.github.brainage04.robobuddy.item;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Lifecycle;
import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.registry.ModTags;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.damagesource.DamageScaling;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.component.DamageResistant;
import org.junit.jupiter.api.Test;

/**
 * A client joining a server without RoboBuddy's datapack has no {@code damaged_core_resistant} tag
 * in its synced damage type registry. The Damaged Robot Core's component initializer runs against
 * that registry when the client joins, so it must not throw.
 */
class DamagedCoreResistanceTest {
    private static final ResourceKey<DamageType> RESISTED =
            ResourceKey.create(Registries.DAMAGE_TYPE, RoboBuddy.id("resisted"));

    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void joiningAServerWithoutTheTagDoesNotThrowAndResistsNothing() {
        final HolderLookup.Provider vanillaServer = provider(false);

        final DamageResistant resistant =
                assertDoesNotThrow(() -> initialisedResistance(vanillaServer));

        assertNotNull(resistant);
        assertEquals(0, resistant.types().stream().count());
    }

    @Test
    void joiningAServerWithTheTagKeepsItsDamageTypes() {
        final HolderLookup.Provider roboBuddyServer = provider(true);

        final DamageResistant resistant = initialisedResistance(roboBuddyServer);

        final Holder<DamageType> resisted = roboBuddyServer.getOrThrow(RESISTED);
        assertEquals(1, resistant.types().stream().count());
        assertTrue(resistant.types().contains(resisted));
    }

    private static HolderLookup.Provider provider(final boolean withTag) {
        final MappedRegistry<DamageType> damageTypes =
                new MappedRegistry<>(Registries.DAMAGE_TYPE, Lifecycle.stable());
        final Holder.Reference<DamageType> resisted =
                damageTypes.register(
                        RESISTED,
                        new DamageType("robobuddy.resisted", DamageScaling.NEVER, 0.0F),
                        RegistrationInfo.BUILT_IN);
        if (withTag) {
            damageTypes.bindTags(Map.of(ModTags.DAMAGED_CORE_RESISTANT, List.of(resisted)));
        }
        damageTypes.freeze();
        return HolderLookup.Provider.create(Stream.of(damageTypes));
    }

    private static DamageResistant initialisedResistance(final HolderLookup.Provider context) {
        return DamagedCoreResistance.of(context);
    }
}
