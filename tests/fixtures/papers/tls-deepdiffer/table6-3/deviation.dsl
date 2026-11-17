BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildRecord and node = client and ruleMsgType = application-data
    Modifications: setM(contentType, invalidByte(0xFF))
