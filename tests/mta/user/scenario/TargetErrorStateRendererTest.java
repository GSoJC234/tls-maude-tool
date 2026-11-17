package mta.user.scenario;

import java.util.List;
import mta.maude.module.renderer.StateExpressionRenderer;
import mta.user.common.StateExpression;
import mta.user.common.UserTerm;
import mta.user.profile.TLSRole;

public final class TargetErrorStateRendererTest {
    private TargetErrorStateRendererTest() {}

    public static void main(String[] args) {
        StateExpressionRenderer renderer = new StateExpressionRenderer();
        assertRendered(renderer, "client", "N1 . CI . @clientState = av[VC-ERROR]");
        assertRendered(renderer, "server", "N2 . SI . @serverState = av[VS-ERROR]");
        assertRendered(new StateExpressionRenderer(TLSRole.Server, TLSRole.Client),
                "target", "N1 . CI . @clientState = av[VC-ERROR]");
        assertRendered(new StateExpressionRenderer(TLSRole.Client, TLSRole.Server),
                "target", "N2 . SI . @serverState = av[VS-ERROR]");

        for (String version : List.of("TLS12", "TLS13")) {
            try {
                renderer.render(new StateExpression.Atom(
                        new UserTerm.Atom("client"), "state",
                        new UserTerm.Call("error", List.of(new UserTerm.Atom(version)))));
                throw new AssertionError("Versioned error state must be rejected: " + version);
            } catch (IllegalArgumentException expected) {
                if (!expected.getMessage().contains("must be error")) {
                    throw new AssertionError("Unexpected rejection: " + expected.getMessage());
                }
            }
        }
    }

    private static void assertRendered(StateExpressionRenderer renderer, String endpoint, String expected) {
        String actual = renderer.render(new StateExpression.Atom(
                new UserTerm.Atom(endpoint), "state", new UserTerm.Atom("error")));
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + ", found " + actual);
        }
    }
}
