# 장학금 맞춤형 알림 시스템

## 프로젝트 개요

사용자의 신청 조건에 맞는 장학공지를 탐색하고 알림을 제공하는 시스템으로, 문자열 탐색 알고리즘의 성능 비교를 목적으로 한다.

## 비교 대상 알고리즘

- Brute Force
- KMP
- Rabin-Karp
- Boyer-Moore2
- Aho-Corasick

## 실험용 데이터셋

| 데이터셋 | 구성 | 데이터 수 | 전체 문자 수 |
|---|---|---:|---:|
| Dataset A | 동국대학교 HTML 본문 | 2,030건 | 2,038,928자 |
| Dataset B | 동국대학교 본문 + 첨부파일 + OCR | 2,648건 | 18,267,992자 |
| Dataset C | 공공데이터포털 장학금 및 학자금 정보 | 1,944행 | 1,590,172자 |

- 메인 데이터셋: Dataset B
- 동국대학교 장학공지 수집 기간: 2017.06.08 ~ 2026.11.27
- Dataset A, B의 연도별 데이터 별도 제공

## 데이터 사용 방법

- 모든 데이터셋은 JSON 형식으로 제공
- 제로폭 공백을 일반 공백으로 변환하는 전처리 완료
- 각 객체의 `body` 항목을 대상으로 문자열 탐색 수행
- 별도의 문자열 전처리 없이 비교실험 가능

## 참고 자료

- [실험용 데이터셋](./experiment-data)
- [데이터 사용 설명서](./experiment-data/README.md)
- [데이터 수집 및 전처리 보고서](./experiment-data/DATASET-REPORT.md)
- [연도별 데이터셋](./experiment-data/by-year)

## 데이터 활용 시 주의 사항

- Dataset A의 게시물은 Dataset B에도 포함되어 있음.
- 전체 데이터와 연도별 데이터를 중복하여 탐색하지 않도록 주의.
- OCR 텍스트에는 일부 문자 인식 오류가 존재할 수 있음.
- 데이터는 팀 프로젝트의 실험 목적으로 사용하며 외부 공유 시 이용허락범위를 확인할 것.

## Java 검색 CLI와 알고리즘 비교 실험

프로젝트 루트에서 JDK 11 이상으로 실행합니다. 기본 데이터는 `experiment-data/dataset-B.json`입니다.

| 작업 | Windows | macOS/Linux |
|---|---|---|
| 학생 조건으로 검색하고 후보 공지 확인 | `run_cli.bat` | `./run_cli.sh` |
| 공지 수와 선택 조건 수를 바꾸며 5개 알고리즘 비교 | `run_experiment.bat` | `./run_experiment.sh` |

비교 실험은 기본값으로 예열 2회와 측정 5회를 수행하고 루트에 `scholarship_exp1.xlsx`와 `scholarship_exp2.xlsx`를 생성합니다. CLI 실행 결과는 `scholarship_result_날짜_시간.xlsx`에 저장됩니다. 실행하는 동안 결과 파일을 닫아 두세요.

2026년 11월 데이터로 실험 2만 실행하려면 `run_experiment.bat experiment-data/dataset-B.json 2 5 2 2026-11`을 실행합니다. macOS/Linux에서는 같은 인자를 `./run_experiment.sh`에 넘기면 됩니다. 인자 순서는 데이터 경로, 예열 횟수, 측정 횟수, 실험 번호(`1`, `2`, `all`), 실험 2 데이터 범위(연도, 월, `all`)입니다.

IntelliJ에서 실행하려면 `src`를 Sources Root로 지정하고 작업 디렉터리를 프로젝트 루트로 설정합니다. 진입점은 `alor.Main`과 `alor.ScholarshipExperiment`입니다.

## 장하코 웹앱

학년, 직전 학기 이수학점, 직전 학기 평점, 전체 평균 평점, 학자금 지원구간을 입력해 동국대 장학 공지 후보를 검색하는 웹앱입니다. 추가 조건 14개와 공지 검색 기간을 선택할 수 있습니다. 검색 조건은 브라우저에 저장하고, 웹 푸시를 켜면 서버에 프로필과 브라우저의 푸시 구독을 저장합니다.

### 로컬 실행

Node.js 24와 JDK 11 이상을 사용합니다. 서버는 첫 검색에서 JDK로 Java 코드를 컴파일하므로 PATH 또는 JAVA_HOME에서 java와 javac를 찾을 수 있어야 합니다. 이 폴더에서 다음 명령을 실행한 뒤 브라우저에서 http://127.0.0.1:8787/ 을 엽니다.

```sh
npm ci
npm run build
npm start
```

개발 중에는 터미널 두 개에서 `npm run server`와 `npm run dev`를 실행하면 Vite가 API 요청을 Node.js 서버로 전달합니다.

### 웹에서 실험 코드 호출

프런트는 POST /api/search에 필수 5개, 추가 조건, 검색 기간을 전달합니다. 장하코 서버는 별도 연결 코드인 [WebSearch.java](./web-bridge/alor/WebSearch.java)를 통해 원본 src/alor의 Dataset, KeywordPlan, ExperimentRunner, ScholarshipMatcher를 호출합니다. 실서비스 검색은 기존 Aho-Corasick으로 한 번 실행합니다. Java가 반환한 후보 ID 순서와 추가 조건을 화면에 표시합니다. 공지 카드의 분류, 자격 요약, 마감일은 같은 Dataset B에서 읽어 표시합니다.

### 공지 데이터와 웹 푸시

웹 검색은 실험용 [Dataset B](./experiment-data/dataset-B.json)의 동국대 공고 2,648건을 검색합니다. 이 파일은 실험에서 사용한 교내 게시판 본문과 첨부파일·OCR 텍스트를 담습니다.

| 원본 필드 | 웹에서의 용도 |
| --- | --- |
| `id` | 공지 식별, 상세 화면과 푸시 링크 연결. `dongguk:` 접두어를 뗀 게시글 번호를 사용합니다. |
| `title` | 목록과 상세 제목, 공지 분류(국가·교내·교외·기타) |
| `publishedDate` | 목록 정렬과 신청 마감일의 연도 해석 |
| `source`, `url` | 수집처 기록, 원문 링크 |
| `body` | 마감일과 대상, 평점·학년·지원구간 판정 규칙, 자격 요약 추출 |

Dataset A는 Dataset B와 공지가 겹치는 HTML 본문용 실험 자료입니다. Dataset C는 게시일 형식과 원본 항목이 다른 공공데이터포털 자료입니다. 두 파일은 실험에서 사용합니다.


- 후보 공지는 실험 코드의 키워드 판정을 통과한 공지입니다. 공지에서 언급되지 않은 조건은 판정에 영향을 주지 않는 경우가 있으므로, 실제 신청 자격은 원문에서 확인합니다.
- 서버는 시작할 때와 이후 30분마다 Dataset B 파일을 확인합니다. 처음 읽은 공지는 기준 목록으로 등록합니다. 이후 파일에 새로 추가된 공지 중 구독자의 실험 검색 후보에 포함되고 공통 마감일이 남은 공지만 푸시를 보냅니다. 알림을 누르면 해당 공지 상세로 이동합니다.
- 휴대폰에서 접속하려면 Node 서버를 HTTPS 프록시 뒤에 배치하고 서버가 실행 상태를 유지해야 합니다. 기본 데이터베이스는 `data/janghako.sqlite`이며, 배포 시 `JANGHAKO_DB`로 영구 저장 볼륨에 위치를 지정할 수 있습니다. 데이터베이스의 VAPID 키를 유지해야 기존 푸시 구독을 계속 사용할 수 있습니다. 배포 환경의 `JANGHAKO_VAPID_SUBJECT`에는 운영 연락처를 설정합니다.
