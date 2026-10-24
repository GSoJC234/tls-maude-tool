package mta.scenario.action;

import de.rub.nds.tlsattacker.core.constants.ProtocolMessageType;
import de.rub.nds.tlsattacker.core.exceptions.ActionExecutionException;
import de.rub.nds.tlsattacker.core.record.Record;
import de.rub.nds.tlsattacker.core.record.serializer.RecordSerializer;
import de.rub.nds.tlsattacker.core.state.State;
import de.rub.nds.tlsattacker.core.workflow.action.ConnectionBoundAction;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlTransient;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Fragments one plaintext handshake record into TLS records of a maximum payload size. */
@XmlRootElement(name = "FragmentHandshakeRecordAction")
public final class FragmentHandshakeRecordAction extends ConnectionBoundAction {

    @XmlTransient private List<Record> recordContainer;
    private int maxFragmentLength;

    public FragmentHandshakeRecordAction() { super(); }

    public FragmentHandshakeRecordAction(
            String alias, List<Record> recordContainer, int maxFragmentLength) {
        super(alias);
        this.recordContainer = recordContainer;
        this.maxFragmentLength = maxFragmentLength;
    }

    @Override
    public void execute(State state) throws ActionExecutionException {
        if (recordContainer == null || recordContainer.size() != 1) {
            throw new ActionExecutionException(
                    "FragmentHandshakeRecordAction requires exactly one built record");
        }
        if (maxFragmentLength <= 0) {
            throw new ActionExecutionException("Maximum handshake record payload must be positive");
        }
        Record original = recordContainer.get(0);
        byte[] fragment = original.getProtocolMessageBytes() == null
                ? null : original.getProtocolMessageBytes().getValue();
        if (fragment == null
                || original.getContentMessageType() != ProtocolMessageType.HANDSHAKE
                || original.getContentType() == null
                || original.getContentType().getValue() != ProtocolMessageType.HANDSHAKE.getValue()
                || original.getProtocolVersion() == null
                || original.getCleanProtocolMessageBytes() == null
                || original.getLength() == null
                || original.getCompleteRecordBytes() == null
                || original.getLength().getValue() != fragment.length
                || !Arrays.equals(fragment, original.getCleanProtocolMessageBytes().getValue())
                || !Arrays.equals(original.getCompleteRecordBytes().getValue(),
                        new RecordSerializer(original).serialize())) {
            throw new ActionExecutionException(
                    "FragmentHandshakeRecordAction requires an unmodified plaintext handshake record");
        }

        List<Record> fragments = new ArrayList<>();
        for (int start = 0; start < fragment.length; start += maxFragmentLength) {
            int end = Math.min(fragment.length, start + maxFragmentLength);
            byte[] payload = Arrays.copyOfRange(fragment, start, end);
            Record record = new Record(original.getMaxRecordLengthConfig());
            record.setShouldPrepare(false);
            record.setContentType(original.getContentType().getValue());
            record.setContentMessageType(ProtocolMessageType.HANDSHAKE);
            record.setProtocolVersion(original.getProtocolVersion().getValue().clone());
            record.setProtocolMessageBytes(payload);
            record.setCleanProtocolMessageBytes(payload);
            record.setLength(payload.length);
            record.setCompleteRecordBytes(new RecordSerializer(record).serialize());
            fragments.add(record);
        }
        recordContainer.clear();
        recordContainer.addAll(fragments);
        setExecuted(true);
    }

    @Override public void reset() { setExecuted(false); }
    @Override public boolean executedAsPlanned() { return true; }
}
