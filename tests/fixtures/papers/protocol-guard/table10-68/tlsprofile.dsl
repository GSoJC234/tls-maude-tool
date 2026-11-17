TLSProfiles:
  tester:
    TestRole: Tester
    TLSRole: Client
    newSessionTicketCount: 1
    SessionTicket: true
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
    reconnectFull: true
  target:
    TestRole: Target
    TLSRole: Server
    newSessionTicketCount: 1
    SessionTicket: true
    LibraryName: "TLSE"
    LibraryVersion: "commit-1af154"
    LibraryPath: "/opt/tlse/build/examples/tlshelloworld"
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
    SupportedGroups: [secp256r1, secp384r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256, rsa_pkcs1_sha256]
    PSKKeyExchangeModes: [psk_dhe_ke]
