package mta.scenario.session;

import de.rub.nds.tcp.TcpStreamContainer;
import de.rub.nds.tlsattacker.core.config.Config;
import de.rub.nds.tlsattacker.core.layer.LayerProcessingResult;
import de.rub.nds.tlsattacker.core.layer.LayerStackProcessingResult;
import de.rub.nds.tlsattacker.core.layer.constant.ImplementedLayers;
import de.rub.nds.tlsattacker.core.layer.constant.StackConfiguration;
import de.rub.nds.tlsattacker.core.workflow.action.MessageAction;
import de.rub.nds.tlsattacker.core.workflow.action.SendAction;
import java.lang.reflect.Field;
import java.util.List;

/** The opt-in HTTP probe must use HTTPS and report only TCP bytes actually sent. */
public final class HttpProbeTransportTest {
    private HttpProbeTransportTest() {}

    public static void main(String[] args) throws Exception {
        TLSSession ordinary = new TLSSession("resources/tls-attacker/default_config.xml");
        check(config(ordinary).getDefaultLayerConfiguration() == StackConfiguration.TLS,
                "Ordinary generated tests must keep the TLS stack");

        TLSSession probed = new TLSSession("resources/tls-attacker/default_config.xml");
        probed.appendHttpProbe("N2 . SI");
        check(config(probed).getDefaultLayerConfiguration() == StackConfiguration.HTTPS,
                "HTTP probe must select the HTTPS stack before ConnectAction executes");
        check(config(ordinary).getDefaultLayerConfiguration() == StackConfiguration.TLS,
                "A probed session must not change another session's TLS stack");

        SendAction noWire = new SendAction();
        noWire.setExecuted(true);
        setResult(noWire, new LayerStackProcessingResult(List.of()));
        check(noWire.executedAsPlanned(),
                "An empty processing result must reproduce the earlier false positive");
        check(!TLSSession.httpRequestSentOnWire(noWire),
                "An executed action without TCP bytes is not a sent HTTP request");

        TcpStreamContainer empty = new TcpStreamContainer();
        empty.setData(new byte[0]);
        setResult(noWire, tcpResult(empty));
        check(!TLSSession.httpRequestSentOnWire(noWire),
                "An empty TCP container is not a sent HTTP request");

        TcpStreamContainer wire = new TcpStreamContainer();
        wire.setData(new byte[] {0x17, 0x03, 0x03, 0x00, 0x01, 0x42});
        setResult(noWire, tcpResult(wire));
        check(TLSSession.httpRequestSentOnWire(noWire),
                "A successful HTTP action with TCP bytes must be recorded as sent");
    }

    private static Config config(TLSSession session) throws Exception {
        Field field = TLSSession.class.getDeclaredField("config");
        field.setAccessible(true);
        return (Config) field.get(session);
    }

    private static void setResult(SendAction action, LayerStackProcessingResult result)
            throws Exception {
        Field field = MessageAction.class.getDeclaredField("layerStackProcessingResult");
        field.setAccessible(true);
        field.set(action, result);
    }

    private static LayerStackProcessingResult tcpResult(TcpStreamContainer container) {
        LayerProcessingResult<TcpStreamContainer> tcp = new LayerProcessingResult<>(
                List.of(container), ImplementedLayers.TCP, true);
        return new LayerStackProcessingResult(List.of(tcp));
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
