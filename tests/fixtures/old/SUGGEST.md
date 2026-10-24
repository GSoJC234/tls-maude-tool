# `old/` fixture 검토에서 나온 수정 제안

이 제안은 취약점 재현을 위한 것이 아니다. fixture 입력과 target 동작을
TLS-Maude-Tool 및 TLS-Library로 더 정확하게 표현하고 실행하기 위한 것이다.

## 우선순위가 높은 개선

### 1. 프로토콜 record 경계를 scenario에서 표현하기

CVE-2023-6937은 ServerHello부터 Finished까지 한 TLS record로 합치는 입력이고,
CVE-2023-6936은 ClientHello record를 분할하는 입력이다. 현재 scenario DSL에
분할 helper는 있지만, 여러 handshake message를 명시적으로 한 record에 담고
record 경계 검사를 BehaviorDeviation으로 지정하는 대응 기능은 없다. 임의의
`noCheck`를 추가하면 관련 없는 검사를 끌 수 있으므로, `GAP`으로 남긴 두
fixture를 정확히 나타내려면 다음이 필요하다.

- 여러 handshake message를 하나의 record payload로 묶는 typed operation
- record boundary, fragment length, handshake message boundary를 구분하는 model
  field와 검증 rule label
- 해당 rule을 선택적으로 바꾸는 BehaviorDeviation modifier

### 2. ECH 및 opaque handshake field를 typed field로 다루기

CVE-2024-0901, CVE-2026-3549, CVE-2026-3849는 각각 empty
TLSInnerPlaintext, ECH payload, ECH retry-config bytes를 요구한다. 현재
byte-reference lowering과 바인딩은 동작하지만, typed protocol field가 없어서
일부 변화는 Maude model에 전달되지 않는다. `tlsInnerPlaintext`, ECH
extension payload, retry-config vector를 Message/BehaviorDeviation 스키마에
추가하고, payload 길이/유효성 검사 rule과 연결하는 편이 정확하다.

### 3. 길이·메모리 효과·수명주기 결함을 protocol outcome과 분리해서 표현하기

CVE-2023-45199의 overlong key share, CVE-2024-30166의 overread,
CVE-2026-5260의 짧은 PKCS#11 premaster, CVE-2023-6936의 callback OOB read는
현재 protocol state만으로 표현할 수 없다. CVE-2026-5260에서는 모든 RSA
ClientKeyExchange를 실패로 표시하는 규칙을 제거했다. 다음과 같은 명시적
효과가 있으면 fixture가 실제 결함 조건을 보존할 수 있다.

- declared length와 실제 payload length를 분리한 KeyShareEntry/extension
  모델
- provider 또는 token에서 반환된 decoded-premaster 길이
- bounded read/copy 결과, callback event, parser/process termination 같은
  implementation outcome
- SSL context clear/reuse 및 객체 수명을 기록하는 lifecycle event

이 효과들은 protocol handshake acceptance와 별도 결과로 남겨야 한다. 현재
추상 상태 표시만으로 인증 우회나 memory corruption을 주장하면 안 된다.

### 4. TLS-Profile에서 provider 및 implementation preference를 선언하기

CVE-2026-5260 Dockerfile은 GnuTLS를 PKCS#11 지원과 함께 빌드하지만, profile은
`PrivateKeyPath`만 지정하고 provider/token 정보를 전달할 수 없다. 또한
CVE-2026-2673은 OpenSSL의 DEFAULT group preference tuple을 flat
`SupportedGroups`로 환원할 수 없다. profile에 다음 선택지를 추가할 수 있다.

- private-key provider URI, module, token/object reference 및 환경 변수
- OpenSSL implementation-default group policy와 개별 named group의 우선순위
- 사용된 policy의 정규화된 런타임 요약을 기록하는 provenance

### 5. TLS-Library에서 custom executable의 실행 인자/환경을 지원하기

몇몇 old Docker는 표준 `gnutls-serv`/`wolfSSL server` 대신 전용 binary나
wrapper를 지정한다. 예: CVE-2022-38152 `clear_server`, CVE-2026-3549
`ech_server`, CVE-2026-3849 `retry_client`, CVE-2026-55962 `pha_server`.
현재 일반 runner의 profile 변환은 custom binary에 맞지 않는 옵션을 붙이거나
특정 option mapping에서 실패할 수 있다. `TLSProfile` 또는 별도 runner config에
허용 가능한 executable arguments/environment를 선언하고, generic arguments와
명확히 분리하는 기능이 필요하다.

### 6. Profile compatibility를 실행 전에 검사하기

CVE-2021-44718의 ChaCha PSK suite는 tls-maude-tool enum과 fixture typed value에는
있지만 현재 formal Maude model에는 symbol이 없다. TLS-Library source의
`session.maude.CipherSuite`에도 해당 suite가 없지만, 기존 packaged runtime으로
첫-message smoke는 동작했다. Source/model/runtime 간 지원 범위를 명시하고,
각 artifact가 같은 protocol vocabulary를 쓰는지 CI에서 확인할 필요가 있다.
실행 전 compatibility report가 있으면 profile load 성공과 model/runtime 실행
가능성을 구분할 수 있다.

- target library/version/role별 지원 cipher, signature, group, option을 검증
- unsupported typed value와 CLI option mapping failure를 한 번에 보고
- profile이 parser에는 유효하지만 runtime에는 지원되지 않는 경우를 명시적
  상태(`PROFILE_RUNTIME_UNSUPPORTED`)로 구분

## Docker fixture의 재현성

`/Users/gsojc234/git/TLS-Library/docker/old` 아래 Dockerfile 일부는 저장소에
없는 `docker/cve/...` 또는 `docker/reproduction/...` 경로를 `COPY`한다. 현재
저장소에서 대응 소스는 `docker/old/<CVE>/` 아래에 있다. 아래 5개 Dockerfile의
build context에서 해당 `COPY`가 실패할 수 있다.

- `2022-38153/DockerFile`
- `2026-3549/DockerFile`
- `2026-3849/DockerFile`
- `2026-42010/DockerFile`
- `2026-55962/DockerFile`

`COPY` 경로를 저장소의 실제 파일 위치에 맞추거나, Dockerfile이 참조하는
reproduction source를 표준 build context로 이동하고 각 이미지의 빌드 smoke
check를 추가하는 것을 제안한다.

## Fixture 정책

Scenario가 표현하는 외부 메시지와 BehaviorDeviation의 모델 변경을 계속
1:1로 확인하고, 모델에 없는 구현 결함을 임의의 `noCheck`나 terminal state로
대체하지 않는 편이 좋다. 새 수정은 `BEHAVIOR_DEVIATION_INDEX.md`의 각 row에
scenario action, 실제 바뀌는 field, 필요한 byte-reference binding, 표현되지
않는 영향의 범위를 함께 기록해야 한다.
