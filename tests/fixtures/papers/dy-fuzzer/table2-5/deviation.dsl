BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildNewSessionTicketV2 and node = server
    Modifications: setM(newSessionTicketSize, invalidByte(0x02BC))
