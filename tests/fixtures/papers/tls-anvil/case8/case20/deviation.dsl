// The ClientHello advertises secp256r1 but omits ec_point_formats.
BehaviorDeviationSpecification:
  // Original BehaviorId: omitEcPointFormats_case20
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: remove(ecPointFormats)
