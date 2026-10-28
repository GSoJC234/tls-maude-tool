TLSProfiles:
  tester:
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-rsa-cert.pem"
    PrivateKeyPath: "/certs/client-rsa-key.pem"
    TestRole: Tester
    TLSRole: Client
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_RSA_WITH_AES_128_CBC_SHA]
    Compressions: [null]
    SignatureAlgorithms: [rsa_pkcs1_sha256]
    ClientHelloSessionId: bytes(0x00)
    ClientHelloSessionIdLength: 1
  target:
    CACertificatePath: "/certs/ca-cert.pem"
    TestRole: Target
    TLSRole: Server
    LibraryName: "MatrixSSL"
    LibraryVersion: "4.5.1-open"
    LibraryPath: "/opt/matrixssl/apps/ssl/server"
    CertificatePath: "/certs/server-rsa-cert.pem"
    PrivateKeyPath: "/certs/server-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_RSA_WITH_AES_128_CBC_SHA]
    Compressions: [null]
    SignatureAlgorithms: [rsa_pkcs1_sha256]
