# 학과 행사 게시판

학생이 학과 특강, 워크숍, 동아리 모임의 홍보글을 작성합니다. 학생이 검토를 요청하면 운영자가 확인하며, 승인된 글만 공개 행사 목록에 나타납니다.

## 실행

Java 17이 필요합니다. 첫 빌드에는 Gradle과 의존성을 내려받을 네트워크 연결이 필요합니다. 운영자 아이디와 비밀번호를 환경변수로 설정하세요.

PowerShell

```powershell
$env:BOARD_ADMIN_USERNAME = 'operator'
$env:BOARD_ADMIN_PASSWORD = Read-Host '운영자 비밀번호 (8자 이상)' -MaskInput
.\gradlew.bat bootRun
```

Linux

```bash
export BOARD_ADMIN_USERNAME=operator
read -rsp '운영자 비밀번호 (8자 이상): ' BOARD_ADMIN_PASSWORD
export BOARD_ADMIN_PASSWORD
./gradlew bootRun
```

브라우저에서 [로컬 게시판](http://127.0.0.1:3000)에 접속하세요. 학생은 화면의 **회원가입**으로 계정을 만듭니다. 운영자는 환경변수로 지정한 계정을 같은 로그인 화면에 입력합니다.

| 환경변수 | 기본값 | 설명 |
| --- | --- | --- |
| `BOARD_ADMIN_USERNAME` | 미설정 | 운영자 아이디. 영문·숫자·밑줄 3~30자 |
| `BOARD_ADMIN_PASSWORD` | 미설정 | 운영자 비밀번호. 8자 이상 및 UTF-8 72바이트 이하 |
| `SERVER_ADDRESS` | `127.0.0.1` | 서버 바인딩 주소 |
| `PORT` | `3000` | 서버 포트 |
| `BOARD_DB_URL` | `jdbc:h2:file:./data/board;WRITE_DELAY=0` | DB 연결 URL |
| `SESSION_COOKIE_SECURE` | `false` | HTTPS로 서비스할 때 `true`로 설정 |

서버를 처음 시작하면 `schema.sql`로 테이블을 생성합니다. 기본 DB는 실행 디렉터리의 `data/`에 저장되며 서버를 재시작해도 학생 계정과 게시글이 유지됩니다.

## 글 상태와 권한

| 상태 | 허용되는 다음 동작 |
| --- | --- |
| 초안 | 작성자가 수정·삭제하거나 검토 요청 |
| 검토 대기 | 운영자가 승인하거나 반려 |
| 공개 | 누구나 공개 목록 또는 상세 조회 |
| 반려 | 작성자가 수정·삭제하거나 다시 검토 요청 |

DB 갱신 조건에 현재 상태를 포함해 같은 글을 동시에 승인해도 한 번만 반영됩니다. 승인과 공개 여부는 게시글의 단일 상태 열로 관리합니다. Spring Security의 세션 인증 및 CSRF 보호를 사용하며 학생 비밀번호는 BCrypt로 해시하여 저장합니다.

## 시연 순서

1. 학생 계정으로 가입하고 로그인한 뒤 글을 작성해 **초안 저장**을 누릅니다.
2. **내 글**에서 **검토 요청**을 누릅니다. 글이 **공개 행사** 목록에 표시되지 않는 것을 확인합니다.
3. 운영자 계정으로 로그인하고 **검토 대기 → 승인 및 공개**를 누릅니다.
4. **공개 행사**에서 글을 확인합니다. 반려를 선택한 경우 학생의 **내 글**에서 수정 후 다시 검토를 요청할 수 있습니다.

## 테스트

Windows에서 `.\gradlew.bat test`, Linux에서 `./gradlew test`를 실행하세요. 테스트는 별도의 인메모리 H2 DB를 사용합니다. 승인 전후 공개 여부, 권한과 CSRF 검사, 중복 승인, 반려 후 재요청, 필수 입력값 검사를 검증합니다.

## JCloud 배포

1. Java 17 환경에서 `./gradlew bootJar`로 실행 파일을 빌드합니다.
2. JCloud에서 환경변수로 운영자 계정을 설정합니다. 서비스가 직접 외부 요청을 받는 경우 `SERVER_ADDRESS=0.0.0.0`으로 지정하고 해당 포트를 열어 주세요. 프록시가 같은 서버에 있다면 기본 바인딩 주소를 사용할 수 있습니다.
3. 쓰기 가능한 영속 디렉터리에서 `java -jar build/libs/webservice-term-project-1.0.0.jar`로 실행합니다. HTTPS 주소를 제공하는 경우 `SESSION_COOKIE_SECURE=true`를 설정합니다.
4. 다른 컴퓨터에서 배포 주소에 접속해 시연 순서를 검증합니다. 제출 시 배포 주소와 역할별 테스트 계정은 LMS에 기록합니다.

## 기존 과제 활용

[웹서비스설계 게시판 API 과제](https://github.com/onestarluv/webservice/commit/bfba5df017ebee5f64ab2c073bce32b391812c67)의 Java 17·Spring Boot 프로젝트, 게시글 API 구조, 요청 검증, 공통 응답, 예외 처리 및 요청 로그를 바탕으로 확장했습니다. 인메모리 게시글·댓글 관리 코드를 행사 게시글 관리로 바꾸고 H2 저장, 회원가입·로그인, 역할별 검토, 공개 화면과 테스트를 추가했습니다.
