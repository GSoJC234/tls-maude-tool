# Suggested tool improvements

These items are residual gaps from the paper-to-fixture review. They are not
unresolved fixture corrections. The fixture-to-paper mapping, typed inputs,
deviation correspondence, and first-message checks are documented in
README.md.

## Runner and validation

1. **Add a built-in bounded send mode.** The local review used temporary
   scenario copies cut after the first send. Add an option that records the
   message name and byte length, writes that message to the local peer, closes
   the connection, and returns a structured result without executing later
   actions.
2. **Separate target detection from target launch.** Add explicit target
   commands, arguments, environment, readiness probe, and timeout fields.
   DY-Fuzzer and ProInspector images contain custom C programs that cannot be
   treated as OpenSSL/wolfSSL version-probe executables.
3. **Add or report unsupported target adapters.** ProtocolGuard uses a
   wolfSSL source commit and TLSE; the current runner does not support those targets.
   tlslite-ng and BoringSSL paper targets also need stable launch/readiness
   handling. Return a structured unsupported-target or startup-failed result
   before attempting to send.
4. **Add a fixture validation command.** It should load every TLSProfile and
   BehaviorDeviation, parse every tester scenario, resolve byte references,
   dynamically compile active scenarios, and report intentional empty
   scenarios separately. The current check was run as a temporary harness and
   is not yet a maintained tool command.
5. **Keep paper mappings in machine-readable data.** A manifest could connect
   fixture path, paper/table/case identifier, target image, and expected first
   message. Generate README tables and test coverage from that source to avoid
   stale hand-maintained mappings.

## Protocol representation

6. **Support raw bytes inside typed enum lists where required.** ProtocolGuard
   case 72 needs an unassigned PSK key-exchange-mode octet. The current
   List{PreSharedKeyExchangeMode} builder normalizes only named enum values,
   so placing invalidByte(...) in the TLSProfile or tester action is not
   supported. Add a narrowly scoped raw-octet item for this field, preserving
   typed names for psk_ke and psk_dhe_ke.
7. **Retain record-header version and CCS payload in the formal model.**
   Table VII and TLS-Anvil cases can build those values in the tester DSL, but
   the Maude model currently abstracts them away. Preserve the typed values
   and add rules for validation and observable outcomes.
8. **Expose certificate details needed by malformed-certificate tests.**
   Add certificate OID, entry-extension, and signature-parameter fields so
   ProtocolGuard rows 57–58 and 64–66 can be expressed without replacing
   certificate structure with opaque bytes.
9. **Model missing connection and transcript state.** Useful additions include
   renegotiation preconditions, ticket cache and age, startup epoch, EMS
   transcript lengths, heartbeat response bounds, and TLS 1.2 CBC
   record-MAC processing. These correspond to explicit limitations listed in
   README.md.
10. **Add compact repeated-value syntax for large lists.** The current
    generated scripts spell out each repeated item in the 151-suite,
    65-signature, and similar probes. A count-preserving repeat form would
    make the inputs easier to audit while still generating the exact
    multiplicity.

Typed semantic constants should remain the default. Use byte(...) or
invalidByte(...) only when the wire value has no corresponding typed value and
the relevant field can preserve that raw octet.
