// TLS-Anvil Table 2 case07. ClientHello가 제안하지 않은 secp521r1 ServerKeyExchange를 보냄; 아래 noCheck 편차가 client 수용을 표현함.
BehaviorDeviationSpecification:
  // Original BehaviorId: acceptUnofferedGroup_case07
  - BehaviorId: deviation1
    Conditions: ruleLabel = processServerKeyExchangeV2 and node = client
    Modifications: noCheck(2)
