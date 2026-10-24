// TLS-Anvil Table 2 case06. 이 실행 이미지가 보낸 supported_groups에 없는 secp160k1 ServerKeyExchange를 보냄; noCheck 편차가 client 수용을 표현함.
BehaviorDeviationSpecification:
  - BehaviorId: acceptUnofferedGroup_case06
    Conditions: ruleLabel = processServerKeyExchangeV2 and node = client
    Modifications: noCheck(2)
