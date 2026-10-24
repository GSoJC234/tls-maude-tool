// Per-finding endpoint profile for TLS-Anvil Table 2 case07; this directory is an independent run unit.
TLSProfiles:
  tester:
    TestRole: Tester
    TLSRole: Server
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-rsa-cert.pem"
    PrivateKeyPath: "/certs/server-rsa-key.pem"
    CACertificateType: ecdsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
  target:
    TestRole: Target
    TLSRole: Client
    LibraryName: "s2n"
    LibraryVersion: "0.10.24"
    LibraryPath: "/opt/s2n/bin/s2nc"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-rsa-cert.pem"
    PrivateKeyPath: "/certs/client-rsa-key.pem"
    CACertificateType: ecdsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256]
    SupportedGroups: [secp256r1, secp384r1, secp521r1]
    Compressions: [null]
