BehaviorDeviationSpecification:
  // ECPointFormats supplies the first extension.
  // Original BehaviorId: duplicateECPointFormatsExtension
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: add(ecPointFormats, [uncompressed])
  // Original BehaviorId: acceptDuplicateClientHelloExtension
  - BehaviorId: deviation2
    Conditions: ruleLabel = processClientHello and node = server
    Modifications: noCheck(5)
