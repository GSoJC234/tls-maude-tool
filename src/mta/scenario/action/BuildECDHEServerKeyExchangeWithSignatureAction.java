package mta.scenario.action;

import de.rub.nds.tlsattacker.core.protocol.ProtocolMessage;
import de.rub.nds.tlsattacker.core.workflow.action.custom.BuildECDHEServerKeyExchangeAction;
import jakarta.xml.bind.annotation.XmlRootElement;
import java.util.List;

/**
 * Compatibility name for traces serialized before the explicit-algorithm overload of
 * {@code buildECDHEServerKeyExchange} became canonical.
 */
@Deprecated
@XmlRootElement(name = "BuildECDHEServerKeyExchangeWithSignatureAction")
public final class BuildECDHEServerKeyExchangeWithSignatureAction
        extends BuildECDHEServerKeyExchangeAction {

    public BuildECDHEServerKeyExchangeWithSignatureAction() {
        super();
    }

    public BuildECDHEServerKeyExchangeWithSignatureAction(
            String alias, List<ProtocolMessage> container) {
        super(alias, container);
    }
}
