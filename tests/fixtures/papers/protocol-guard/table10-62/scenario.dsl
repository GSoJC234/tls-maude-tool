StateProposition [serverDisconnected]: server.state = maude("VS-DISCONNECTED") and server.nthHandshake = 1
ActionProposition [resumptionClientHello]: ruleLabel = buildClientHello and node = client and nthHandshake = 2

ScenarioProperty:
  anyStep* ;
  serverDisconnected ;
  anyStep* ;
  resumptionClientHello
