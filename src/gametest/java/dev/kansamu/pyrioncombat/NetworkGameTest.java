package dev.kansamu.pyrioncombat;

import io.netty.buffer.Unpooled;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.negotiation.NegotiableNetworkComponent;
import net.neoforged.neoforge.network.negotiation.NetworkComponentNegotiator;
import net.neoforged.neoforge.network.registration.PayloadRegistration;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

@GameTestHolder("pyrion")
@PrefixGameTestTemplate(false)
public final class NetworkGameTest {
    @GameTest(template="kiln_test")
    @SuppressWarnings("unchecked")
    public static void mixedInstallations(GameTestHelper test) throws ReflectiveOperationException {
        // NeoForge 21.1.268 exposes the full optional/flow flags only to configuration listeners.
        // Read the actual registration table in this test fixture without loading client-only classes.
        var field = NetworkRegistry.class.getDeclaredField("PAYLOAD_REGISTRATIONS");
        field.setAccessible(true);
        var registry = (Map<ConnectionProtocol, Map<ResourceLocation, PayloadRegistration<?>>>)field.get(null);
        var both = registry.get(ConnectionProtocol.PLAY).values().stream()
                .map(NegotiableNetworkComponent::new).toList();
        var base = both.stream().filter(c -> !c.id().getNamespace().equals(PyrionCombat.ID)).toList();
        test.assertTrue(both.size() == base.size()+6, "Wrong addon registration count");
        var legacy = both.stream().filter(c -> !c.id().equals(CombatNetwork.Gauge.TYPE.id())).toList();
        var mixed = NetworkComponentNegotiator.negotiate(legacy,both);
        test.assertTrue(mixed.success() && mixed.components().size() == legacy.size()
                && !CombatNetwork.complete(id -> legacy.stream().anyMatch(c -> c.id().equals(id))),
                "Legacy versions must connect without enabling an invisible stamina cost");
        var previous=both.stream().filter(c -> !c.id().equals(CombatNetwork.Input.TYPE.id())
                && !c.id().equals(CombatNetwork.Motion.TYPE.id())).toList();
        test.assertTrue(NetworkComponentNegotiator.negotiate(previous,both).success()
                && CombatNetwork.negotiated(PyrionCombat.ALL,id->previous.stream().anyMatch(c->c.id().equals(id)))==7
                && CombatNetwork.negotiated(PyrionCombat.ALL,id->!id.equals(CombatNetwork.Motion.TYPE.id()))==7
                && CombatNetwork.negotiated(PyrionCombat.ALL,id->true)==15,"Technique channel negotiation");
        var paired = NetworkComponentNegotiator.negotiate(both,both);
        var serverOnly = NetworkComponentNegotiator.negotiate(both,base);
        var clientOnly = NetworkComponentNegotiator.negotiate(base,both);
        test.assertTrue(paired.success() && paired.components().size() == both.size()
                && serverOnly.success() && serverOnly.components().size() == base.size()
                && clientOnly.success() && clientOnly.components().size() == base.size(), "Optional handshake failed");
        test.succeed();
    }

    @GameTest(template="kiln_test")
    public static void packetRoundTrips(GameTestHelper test) {
        var buf = Unpooled.buffer();
        try {
            var options = new CombatNetwork.Preferences(PyrionCombat.ALL);
            var step = new CombatNetwork.Request(CombatStep.FORWARD | CombatStep.DOWN);
            var brake = new CombatNetwork.Request(CombatNetwork.Request.BRAKE);
            var technique = new CombatNetwork.Input(193,CombatNetwork.Input.PRESS);
            var motion = new CombatNetwork.Motion(321,AttackMove.CHOP.ordinal(),5000000000L,19);
            var reply = new CombatNetwork.Feedback(CombatNetwork.ROLL, CombatStep.LAND, -.6f, .8f);
            var gauge = new CombatNetwork.Gauge(new Stamina(70, 5000000000L), 30, false);
            var warning = new CombatNetwork.Gauge(new Stamina(0, 93), 0, true);
            CombatNetwork.Preferences.CODEC.encode(buf, options);
            CombatNetwork.Request.CODEC.encode(buf, step);
            CombatNetwork.Request.CODEC.encode(buf, brake);
            CombatNetwork.Input.CODEC.encode(buf, technique);
            CombatNetwork.Motion.CODEC.encode(buf, motion);
            CombatNetwork.Feedback.CODEC.encode(buf, reply);
            CombatNetwork.Gauge.CODEC.encode(buf, gauge);
            CombatNetwork.Gauge.CODEC.encode(buf, warning);
            test.assertTrue(options.equals(CombatNetwork.Preferences.CODEC.decode(buf))
                    && step.equals(CombatNetwork.Request.CODEC.decode(buf))
                    && brake.equals(CombatNetwork.Request.CODEC.decode(buf))
                    && technique.equals(CombatNetwork.Input.CODEC.decode(buf))
                    && motion.equals(CombatNetwork.Motion.CODEC.decode(buf))
                    && reply.equals(CombatNetwork.Feedback.CODEC.decode(buf))
                    && gauge.equals(CombatNetwork.Gauge.CODEC.decode(buf))
                    && warning.equals(CombatNetwork.Gauge.CODEC.decode(buf))
                    && !buf.isReadable(), "Packet codec mismatch");
        } finally {
            buf.release();
        }
        test.succeed();
    }
}
