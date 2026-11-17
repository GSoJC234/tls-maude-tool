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
    SignatureAlgorithms: [rsa_pkcs1_sha256]
  target:
    TestRole: Target
    TLSRole: Server
    LibraryName: "openSSL"
    LibraryVersion: "1.0.1g"
    LibraryPath: "/opt/openssl/bin/server_harness"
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
    SignatureAlgorithms: [rsa_pkcs1_sha256]
    TargetHarness: "cve-2014-0198-server"
    SSLModeReleaseBuffers: true
    SSLModeEnablePartialWrite: true
    NonblockingWrite: true
    ServerApplicationWriteBytes: 50000
    PendingWriteBufferCapacity: 1024
