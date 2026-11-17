TLSProfiles:
  tester:
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-rsa-cert.pem"
    PrivateKeyPath: "/certs/client-rsa-key.pem"
    TestRole: Tester
    newSessionTicketCount: 1
    applicationDataCount: 1
    TLSRole: Client
    CACertificateType: ecdsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedGroups: [secp521r1, secp256r1]
    SignatureAlgorithms: [rsa_pss_rsae_sha256, rsa_pkcs1_sha256, ecdsa_secp256r1_sha256]
    SupportedVersions: [TLS13]
    KeyShares: [secp521r1]
    SessionTicket: true
    ApplicationDataReq: true
  target:
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-rsa-cert.pem"
    PrivateKeyPath: "/certs/server-rsa-key.pem"
    TestRole: Target
    newSessionTicketCount: 1
    applicationDataCount: 1
    TLSRole: Server
    resume: true
    LibraryName: "wolfSSL"
    LibraryVersion: "5.5.0"
    LibraryPath: "/opt/wolfssl-server"
    CACertificateType: ecdsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    CertificateRequest: false
    SessionTicket: true
    HelloRetryRequest: true
    SupportedGroups: [secp256r1]
    SignatureAlgorithms: [rsa_pss_rsae_sha256, ecdsa_secp256r1_sha256]
    SupportedVersions: [TLS13]
    KeyShares: [secp256r1]
    PSKKeyExchangeModes: [psk_dhe_ke]
