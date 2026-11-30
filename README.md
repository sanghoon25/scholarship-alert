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

- [실험용 데이터셋](https://github.com/sanghoon25/scholarship-alert/tree/2aeb353822c0ebcc2e848b147f7a24d8032250c3/experiment-data)
- [데이터 사용 설명서](https://github.com/sanghoon25/scholarship-alert/blob/2aeb353822c0ebcc2e848b147f7a24d8032250c3/experiment-data/README.md)
- [데이터 수집 및 전처리 보고서](https://github.com/sanghoon25/scholarship-alert/blob/2aeb353822c0ebcc2e848b147f7a24d8032250c3/experiment-data/DATASET-REPORT.md)
- [연도별 데이터셋](https://github.com/sanghoon25/scholarship-alert/tree/2aeb353822c0ebcc2e848b147f7a24d8032250c3/experiment-data/by-year)

## 데이터 활용 시 주의 사항

- Dataset A의 게시물은 Dataset B에도 포함되어 있음.
- 전체 데이터와 연도별 데이터를 중복하여 탐색하지 않도록 주의.
- OCR 텍스트에는 일부 문자 인식 오류가 존재할 수 있음.
- 데이터는 팀 프로젝트의 실험 목적으로 사용하며 외부 공유 시 이용허락범위를 확인할 것.

## 장하코 웹앱

동국대 장학공지를 학년·학과·재학 상태에 맞춰 확인하는 모바일 우선 웹앱입니다. 첫 방문에는 프로필을 브라우저에 저장합니다. 학생이 웹 푸시를 켜면 서버에 프로필과 해당 브라우저의 푸시 구독을 저장합니다.

### 로컬 실행

Node.js 24를 사용합니다. 이 폴더에서 다음 명령을 실행한 뒤 브라우저에서 http://127.0.0.1:8787/ 을 엽니다.

```sh
npm ci
npm run build
npm start
```

개발 중에는 터미널 두 개에서 `npm run server`와 `npm run dev`를 실행하면 Vite가 API 요청을 Node.js 서버로 전달합니다.

### 공고와 웹 푸시

- 실행 중인 서버는 시작할 때와 이후 30분마다 동국대 공개 장학공지의 첫 페이지를 확인합니다. 게시글 ID로 중복을 방지하고 원문 링크를 보관합니다.
- 지원 자격과 마감일은 명확한 본문 표기만 자동으로 적용합니다. 첨부 또는 복합 조건을 확인해야 하는 공고는 전체 공고에서 원문을 볼 수 있고 푸시 발송에서 제외됩니다.
- 서버는 첫 수집이 끝난 뒤 발견한 공고 중 신청 마감일이 남아 있고 조건을 충족하는 공고만 구독에 발송합니다. 알림을 누르면 웹앱의 공고 상세로 이동합니다.
- 휴대폰에서 접속하려면 Node 서버를 HTTPS 프록시 뒤에 배치하고 서버가 실행 상태를 유지해야 합니다. 기본 데이터베이스는 `data/janghako.sqlite`이며, 배포 시 `JANGHAKO_DB`로 영구 저장 볼륨에 위치를 지정할 수 있습니다. 데이터베이스의 VAPID 키를 유지해야 기존 푸시 구독을 계속 사용할 수 있습니다. 배포 환경의 `JANGHAKO_VAPID_SUBJECT`에는 운영 연락처를 설정합니다.
