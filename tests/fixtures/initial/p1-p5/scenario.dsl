StateProposition [targetError]: target.state = error

ActionProposition [deviationPatterns]:
  ruleLabel = addUnexpectedExtension or
  ruleLabel = removeNecessaryExtension or
  ruleLabel = changeMessageFieldValues or
  ruleLabel = skipExpectedMessage or
  ruleLabel = injectMessage
ActionProposition [targetAlertProcessed]:
  ruleLabel = processClientAlertAndClose or
  ruleLabel = processServerAlertAndClose

ScenarioProperty [initialSpecViolation]:
  anyStep* ;
  deviationPatterns ;
  anyStep* ;
  targetError ;
  targetAlertProcessed
