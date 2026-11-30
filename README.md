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
