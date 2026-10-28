BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client and nthHandshake = 2
    Modifications: setM(cipherSuites, [TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256]) and remove(supportedGroups) and add(pskKeyExchangeMode, [psk_dhe_ke])
  - BehaviorId: deviation2
    Conditions: ruleLabel = buildSecondClientHelloV3 and node = client and nthHandshake = 2
    Modifications: setM(cipherSuites, [TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256]) and remove(supportedGroups) and add(pskKeyExchangeMode, [psk_dhe_ke])
