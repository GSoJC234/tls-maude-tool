// Per-finding endpoint profile for TLS-Anvil Table 2 case07; this directory is an independent run unit.
TLSProfiles:
  tester:
    TestRole: Tester
    NodeId: N1.SI
    TLSRole: Server
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-rsa-cert.pem"
    PrivateKeyPath: "/certs/server-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedGroups: [secp521r1]
    SignatureAlgorithms: [rsa_pkcs1_sha256]
  target:
    TestRole: Target
    TLSRole: Client
    LibraryName: "s2n"
    LibraryVersion: "0.10.24"
    LibraryPath: "/opt/s2n/bin/s2nc"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-rsa-cert.pem"
    PrivateKeyPath: "/certs/client-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256]
    SupportedGroups: [secp256r1, secp384r1]
    SignatureAlgorithms: [rsa_pkcs1_sha256]
    Compressions: [null]
