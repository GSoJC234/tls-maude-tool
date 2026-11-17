// TLS-Anvil Table 2 case03 / CVE-2021-3336.
// The malicious server sends an empty TLS 1.3 Certificate list.
// CertificateVerify and Finished remain otherwise normal.
BehaviorDeviationSpecification:
  // Original BehaviorId: sendEmptyServerCertificate_case03
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildServerCertificateV3 and node = server
    Modifications: setM(certificateList, empty_certificate_list)
