// The tester profile sends opaque supported_groups bytes 0x7B7C.
// Add EC point formats to the ClientHello, as in the assumed trace.
// The validated assumed trace expects the offered static-RSA suite.
BehaviorDeviationSpecification:
  // Original BehaviorId: addEcPointFormat_case17
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: add(ecPointFormats, [uncompressed])
  // Original BehaviorId: selectStaticRsaSuite_case17
  - BehaviorId: deviation2
    Conditions: ruleLabel = processClientHello and node = server
    Modifications: setF(selectedCipherSuite, TLS_RSA_WITH_AES_128_CBC_SHA)
