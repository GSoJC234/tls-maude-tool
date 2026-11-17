// The ClientHello carries EC point formats without a supported_groups extension.
// Add EC point formats to the ClientHello, as in the assumed trace.
// The assumed trace expects the offered static-RSA suite.
BehaviorDeviationSpecification:
  // Original BehaviorId: addEcPointFormat_case17
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: add(ecPointFormats, [uncompressed])
