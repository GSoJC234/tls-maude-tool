TLSProfiles:
  tester:
    TestRole: Tester
    TLSRole: Client
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-ecc-cert.pem"
    PrivateKeyPath: "/certs/client-ecc-key.pem"
    CACertificateType: ecdsa
    CertificateType: ecdsa
    PrivateKeyType: ecdsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedVersions: [TLS13]
    SupportedGroups: [secp256r1]
    KeyShares: [secp256r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256]
    PSKKeyExchangeModes: [psk_dhe_ke]
    NewSessionTicketWait: true
    Reconnect: true
    EarlyDataReq: true
    // EarlyDataStartHandshake scopes EarlyDataReq and this payload to CH2 only.
    EarlyDataPayload: bytes(0x49443632)
    EarlyDataStartHandshake: 2
  target:
    TestRole: Target
    TLSRole: Server
    LibraryName: "wolfSSL"
    LibraryVersion: "commit-7fb750"
    LibraryPath: "/opt/wolfssl-src/examples/server/server"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-ecc-cert.pem"
    PrivateKeyPath: "/certs/server-ecc-key.pem"
    CACertificateType: ecdsa
    CertificateType: ecdsa
    PrivateKeyType: ecdsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedVersions: [TLS13]
    SupportedGroups: [secp256r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256, rsa_pkcs1_sha256]
    PSKKeyExchangeModes: [psk_dhe_ke]
    NewSessionTicketReq: true
    CertificateRequest: false
    EarlyData: true
    EarlyDataWait: true
