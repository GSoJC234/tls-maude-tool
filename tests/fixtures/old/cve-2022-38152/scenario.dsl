ActionProposition [receiveTicket]: ruleLabel = processNewSessionTicketV3
ActionProposition [triggerDeviation]: ruleLabel = deviation1

ScenarioProperty:
  anyStep* ;
  receiveTicket ;
  anyStep* ;
  triggerDeviation
