// TLS-Anvil Table 2 case12. HRR requests secp384r1; scenario continues through the retry ClientHello and TLS 1.3 server flight. MatrixSSL emits BAD_RECORD_MAC, so target failure and MTA transcript/key-schedule error are not yet distinguishable.
BehaviorDeviationSpecification:
  // No additional behavior deviation is encoded for this finding.
