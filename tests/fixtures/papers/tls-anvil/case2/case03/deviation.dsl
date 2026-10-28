// TLS-Anvil Table 2 case03. 빈 TLS 1.3 Certificate 뒤 RSA-PSS CertificateVerify와 Finished를 보냄. 편차는 empty-certificate 수용과 peer key 없이 진행하는 동작을 표시함.
BehaviorDeviationSpecification:
  // Original BehaviorId: acceptEmptyServerCertificate_case03
  - BehaviorId: deviation1
    Conditions: ruleLabel = processServerCertificateV3 and node = client
    Modifications: noCheck(1)
  // Original BehaviorId: continueWithoutPeerKey_case03
  - BehaviorId: deviation2
    Conditions: ruleLabel = processServerCertificateVerifyV3 and node = client
    Modifications: noCheck(3) and noCheck(7)
