# 장학금 문자열 탐색 실험 데이터

세 파일 모두 UTF-8(BOM 없음) JSON 배열입니다. 각 객체의 `body`는 전처리가 완료된 탐색 대상입니다.

| 파일 | 구성 | 행 수 |
| --- | --- | ---: |
| [dataset-A.json](dataset-A.json) | 동국대 HTML 본문 | 2,030 |
| [dataset-B.json](dataset-B.json) | 동국대 HTML 본문과 첨부파일·OCR 텍스트를 합친 메인 데이터 | 2,648 |
| [dataset-C.json](dataset-C.json) | 공공데이터포털의 장학금·학자금 정보 | 1,944 |

A의 게시물 ID는 모두 B에 포함됩니다. 같은 공지에 첨부·OCR 텍스트를 합쳤을 때의 차이를 비교할 수 있으며, 두 데이터셋을 독립 표본으로 계산하면 공지가 중복됩니다.

## JSON 구조

| 필드 | 의미 |
| --- | --- |
| `id` | 문자열 식별자. A와 B는 기존 게시물 ID, C는 번호 양끝 공백을 정리한 `data.go.kr:15028252:<번호>` |
| `title` | 공지 제목 또는 공공데이터 상품명 |
| `publishedDate` | A와 B의 공지 날짜. C에는 행별 게시일이 없어 `null` |
| `source` | A와 B의 수집 기관 식별자 또는 C의 공공데이터포털 자료 URL |
| `url` | 공지 상세 주소 또는 C의 원본 홈페이지 주소. C의 주소가 비면 포털 주소 |
| `body` | 적용할 검색 문자열 |
| `type`, `sourceUrl`, `fields` | C에만 존재. 원본 `상품구분`의 장학금·학자금 유형, 포털 자료 주소, 원본 22개 필드 |

세 데이터셋 모두 제목은 `title`에 따로 둡니다. HTML이나 첨부 원문에서 제목이 자연스럽게 반복되면 그대로 들어갑니다. C는 `상품명`을 제외한 21개 필드를 원본 열 순으로 `항목명: 값` 형식으로 연결합니다. 원본 필드값은 `fields`에서 확인할 수 있습니다.

## Java에서 읽기

기존 Maven 프로젝트에 있는 Gson으로 읽습니다. 아래의 예시는 메인 데이터셋을 사용합니다.

```java
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

Path file = Path.of("experiment-data", "dataset-B.json");
List<char[]> texts = new ArrayList<>();
try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
    JsonArray rows = new Gson().fromJson(reader, JsonArray.class);
    for (var row : rows) {
        String body = row.getAsJsonObject().get("body").getAsString();
        texts.add(body.toCharArray());
    }
}
```

비교 대상 알고리즘에는 같은 `texts`를 사용하고, 실행 시간 측정은 JSON 읽기와 자료형 변환을 마친 뒤 시작합니다. `body`에서 U+200B는 U+0020으로 이미 바뀌었습니다. 줄바꿈·연속 공백을 유지하려면 `trim()`이나 추가 정규화를 적용하지 않습니다.

## 재생성

프로젝트 루트에서 아래 명령을 실행하면 기존 수집 파일을 읽어 새로운 폴더를 만듭니다. 결과 폴더가 이미 있으면 다른 이름을 지정합니다.

```powershell
mvn -o compile exec:java "-Dexec.args=experiment-data experiment-data-rebuilt"
```

실측 통계, 실패 원인, 원본 처리 및 자료 이용 범위는 [DATASET-REPORT.md](DATASET-REPORT.md)에 있습니다.


## 연도별 데이터셋

동국대 공지는 `publishedDate`의 작성 연도에 따라 2017년부터 2026년까지 나뉩니다. [A 연도별 폴더](by-year/dataset-A)와 [B 연도별 폴더](by-year/dataset-B)에 각각 `2017.json`부터 `2026.json`까지 있습니다. C에는 공공데이터 행별 게시일이 없어 기존 통합 파일을 사용합니다.

특정 연도를 실험하려면 위의 Java 예제에서 파일 경로만 바꿉니다.

```java
Path file = Path.of("experiment-data", "by-year", "dataset-B", "2026.json");
```

각 파일은 같은 JSON 배열 구조를 사용합니다. `body`는 기존 전처리 상태 그대로이므로 `body.toCharArray()`로 사용할 수 있습니다. 같은 연도의 A와 B에는 공통 게시물이 있습니다.

[연도별 통계 CSV](by-year/YEARLY-STATISTICS.csv)에서 게시물 수, 문자 수 분포, 파일 크기를 확인할 수 있습니다.
