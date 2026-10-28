TLSProfiles:
  tester:
    TestRole: Tester
    TLSRole: Client
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-rsa-cert.pem"
    PrivateKeyPath: "/certs/client-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_RSA_WITH_AES_128_CBC_SHA]
    Compressions: [null]
    HeartbeatExtensionMode: bytes(0x01)
    HeartbeatRequest: heartbeat(bytes(0x01), 1, bytes(0x41), byte("00000000000000000000000000000000"))
  target:
    TestRole: Target
    TLSRole: Server
    LibraryName: "openSSL"
    LibraryVersion: "1.0.1f"
    LibraryPath: "/opt/openssl/bin/openssl"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-rsa-cert.pem"
    PrivateKeyPath: "/certs/server-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_RSA_WITH_AES_128_CBC_SHA]
    Compressions: [null]
    HeartbeatSupport: true
