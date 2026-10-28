// Per-finding endpoint profile for TLS-Anvil Table 2 case10; this directory is an independent run unit.
TLSProfiles:
  tester:
    TestRole: Tester
    NodeId: N1.SI
    TLSRole: Server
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
    SupportedGroups: [secp384r1]
    KeyShares: [secp384r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256]
    splitHandshake: hello-retry-request(4)
  target:
    TestRole: Target
    TLSRole: Client
    LibraryName: "gnuTLS"
    LibraryVersion: "3.7.0"
    LibraryPath: "/opt/gnutls/bin/gnutls-cli"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-rsa-cert.pem"
    PrivateKeyPath: "/certs/client-rsa-key.pem"
    CACertificateType: ecdsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    SupportedVersions: [TLS13]
    ClientHelloSessionId: sessionId(0)
    ClientHelloSessionIdLength: 0
    SignatureAlgorithms: [ecdsa_secp256r1_sha256]
    SupportedGroups: [secp256r1, secp384r1]
    KeyShares: [secp256r1]
    Compressions: [null]
