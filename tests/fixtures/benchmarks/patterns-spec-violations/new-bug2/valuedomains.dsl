ValueDomains:
  MessageField: [certificateList]
  TLSMsgType: [certificate]
  CertificateListValue: [empty_certificate_list]
TypeMappings:
  getType:
    certificateList: CertificateListValue
Instances:
  changeMessageFieldValues:
    - msgField: certificateList
      msgValue: empty_certificate_list
      msgType: certificate
