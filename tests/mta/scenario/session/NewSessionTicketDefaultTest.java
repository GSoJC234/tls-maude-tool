package mta.scenario.session;

import de.rub.nds.tlsattacker.core.state.SessionTicket;
import java.lang.reflect.Method;
import java.util.List;
import mta.protocol.Variable;
import mta.scenario.variable.ConstantVariable;

/** Verifies the default and explicit NewSessionTicket identity sizes. */
public final class NewSessionTicketDefaultTest {
    private NewSessionTicketDefaultTest() {}

    public static void main(String[] args) throws Exception {
        TLSSession session = new TLSSession("resources/tls-attacker/default_config.xml");
        Variable nonce = constant(new byte[] {1, 2, 3, 4});

        Method defaultGenerator = TLSSession.class.getMethod("generateTicket", Variable.class);
        Variable defaultTicket = (Variable) defaultGenerator.invoke(session, nonce);
        check(identitySize(defaultTicket) == 32,
                "NewSessionTicket must default to a 32-byte identity");

        Variable modifiedTicket = session.generateTicket(constant(700), nonce);
        check(identitySize(modifiedTicket) == 700,
                "Explicit newSessionTicketSize deviation must override the default");

        Variable referencedTicket = session.generateTicket(
                constant(new byte[] {0x02, (byte) 0xbc}), nonce);
        check(identitySize(referencedTicket) == 700,
                "invalidByteRef ticket size must decode its two wire bytes to 700");
    }

    private static int identitySize(Variable ticket) {
        SessionTicket value = (SessionTicket) ticket.getValue().get(0);
        return value.getIdentity().getValue().length;
    }

    private static <T> Variable constant(T value) {
        return new ConstantVariable<>(List.of(value));
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
