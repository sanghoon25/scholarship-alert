package alor;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class XlsxWriter { // 외부 라이브러리 없이 .xlsx 파일을 만드는 작은 도구(xlsx는 XML 파일들을 zip으로 묶은 형식이다)

    public static class Sheet { // 시트 하나
        final String name; // 시트 이름
        final List<Object[]> rows = new ArrayList<>(); // 행 목록
        final List<Boolean> bold = new ArrayList<>(); // 행별 굵은 글씨(머리글) 여부

        Sheet(String name) { this.name = name; } // 이름을 받는다

        public Sheet header(Object... cells) { rows.add(cells); bold.add(true); return this; } // 머리글 행(굵게)
        public Sheet row(Object... cells) { rows.add(cells); bold.add(false); return this; } // 일반 행
    }

    private final List<Sheet> sheets = new ArrayList<>(); // 시트 목록

    public Sheet addSheet(String name) { // 시트를 추가한다(이름은 31자 이하, []:*?/\ 사용 불가)
        String safe = name.replaceAll("[\\[\\]:*?/\\\\]", "_"); // 사용할 수 없는 글자를 _로 바꾼다
        if (safe.length() > 31) safe = safe.substring(0, 31); // 31자로 자른다
        Sheet s = new Sheet(safe); // 새 시트
        sheets.add(s); // 목록에 추가
        return s; // 반환
    }

    static String esc(String s) { // XML에서 쓸 수 없는 글자를 처리한다
        StringBuilder sb = new StringBuilder(); // 결과
        for (int i = 0; i < s.length(); i++) { // 글자마다
            char c = s.charAt(i); // 글자
            if (c == '&') sb.append("&amp;"); // &
            else if (c == '<') sb.append("&lt;"); // <
            else if (c == '>') sb.append("&gt;"); // >
            else if (c == '"') sb.append("&quot;"); // "
            else if (c < 0x20 && c != '\t' && c != '\n' && c != '\r') continue; // 제어 문자는 버린다
            else sb.append(c); // 그대로
        }
        return sb.toString(); // 반환
    }

    static String col(int i) { // 열 번호(0부터) → A, B, ..., Z, AA, ...
        StringBuilder sb = new StringBuilder(); // 결과
        for (int n = i; n >= 0; n = n / 26 - 1) sb.insert(0, (char) ('A' + n % 26)); // 26진법 비슷하게
        return sb.toString(); // 반환
    }

    private String sheetXml(Sheet s) { // 시트 하나의 XML
        int maxCols = 0; // 가장 긴 행의 칸 수
        for (Object[] r : s.rows) maxCols = Math.max(maxCols, r.length); // 계산
        double[] width = new double[maxCols]; // 열 너비
        for (Object[] r : s.rows) { // 행마다
            for (int c = 0; c < r.length; c++) { // 칸마다
                String t = r[c] == null ? "" : r[c].toString(); // 보이는 글자
                double w = 0; // 글자 폭
                for (int k = 0; k < t.length(); k++) w += t.charAt(k) > 0x2E80 ? 2.0 : 1.0; // 한글은 영문의 2배 폭으로 계산
                width[c] = Math.max(width[c], Math.min(60, w + 2)); // 최대 60
            }
        }
        StringBuilder sb = new StringBuilder(); // XML 본문
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n");
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
        if (maxCols > 0) { // 열 너비 지정
            sb.append("<cols>");
            for (int c = 0; c < maxCols; c++) sb.append("<col min=\"").append(c + 1).append("\" max=\"").append(c + 1).append("\" width=\"").append(Math.max(8, width[c])).append("\" customWidth=\"1\"/>");
            sb.append("</cols>");
        }
        sb.append("<sheetData>");
        for (int r = 0; r < s.rows.size(); r++) { // 행마다
            sb.append("<row r=\"").append(r + 1).append("\">");
            Object[] cells = s.rows.get(r); // 이 행의 칸들
            for (int c = 0; c < cells.length; c++) { // 칸마다
                Object v = cells[c]; // 값
                if (v == null) continue; // 빈 칸
                String ref = col(c) + (r + 1); // 예: B3
                if (v instanceof Number) { // 숫자
                    double d = ((Number) v).doubleValue(); // 값
                    if (Double.isNaN(d) || Double.isInfinite(d)) continue; // 표현할 수 없으면 빈 칸
                    int style = s.bold.get(r) ? 1 : (v instanceof Double || v instanceof Float) ? 3 : 2; // 굵게 / 소수 3자리 / 천 단위 쉼표
                    sb.append("<c r=\"").append(ref).append("\" s=\"").append(style).append("\"><v>").append(v instanceof Double || v instanceof Float ? Double.toString(d) : Long.toString(((Number) v).longValue())).append("</v></c>");
                } else { // 글자
                    sb.append("<c r=\"").append(ref).append("\" t=\"inlineStr\" s=\"").append(s.bold.get(r) ? 1 : 0).append("\"><is><t xml:space=\"preserve\">").append(esc(v.toString())).append("</t></is></c>");
                }
            }
            sb.append("</row>");
        }
        sb.append("</sheetData></worksheet>");
        return sb.toString(); // 반환
    }

    private static void put(ZipOutputStream z, String name, String content) throws IOException { // zip 안에 파일 하나를 넣는다
        z.putNextEntry(new ZipEntry(name)); // 파일 시작
        z.write(content.getBytes(StandardCharsets.UTF_8)); // 내용(UTF-8)
        z.closeEntry(); // 파일 끝
    }

    public void save(String path) throws IOException { // .xlsx 파일로 저장한다
        String ns = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"; // 기본 이름공간
        String rel = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"; // 관계 이름공간
        String head = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"; // XML 선언
        try (OutputStream os = Files.newOutputStream(Paths.get(path)); ZipOutputStream z = new ZipOutputStream(os, StandardCharsets.UTF_8)) {
            StringBuilder ct = new StringBuilder(head); // [Content_Types].xml
            ct.append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">");
            ct.append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>");
            ct.append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>");
            ct.append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>");
            ct.append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>");
            for (int i = 1; i <= sheets.size(); i++) ct.append("<Override PartName=\"/xl/worksheets/sheet").append(i).append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
            ct.append("</Types>");
            put(z, "[Content_Types].xml", ct.toString());

            put(z, "_rels/.rels", head + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"" + rel + "/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");

            StringBuilder wb = new StringBuilder(head); // workbook.xml
            wb.append("<workbook xmlns=\"").append(ns).append("\" xmlns:r=\"").append(rel).append("\"><sheets>");
            for (int i = 0; i < sheets.size(); i++) wb.append("<sheet name=\"").append(esc(sheets.get(i).name)).append("\" sheetId=\"").append(i + 1).append("\" r:id=\"rId").append(i + 1).append("\"/>");
            wb.append("</sheets></workbook>");
            put(z, "xl/workbook.xml", wb.toString());

            StringBuilder wr = new StringBuilder(head); // workbook.xml.rels
            wr.append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");
            for (int i = 1; i <= sheets.size(); i++) wr.append("<Relationship Id=\"rId").append(i).append("\" Type=\"").append(rel).append("/worksheet\" Target=\"worksheets/sheet").append(i).append(".xml\"/>");
            wr.append("<Relationship Id=\"rId").append(sheets.size() + 1).append("\" Type=\"").append(rel).append("/styles\" Target=\"styles.xml\"/></Relationships>");
            put(z, "xl/_rels/workbook.xml.rels", wr.toString());

            put(z, "xl/styles.xml", head + "<styleSheet xmlns=\"" + ns + "\">" // 스타일: 0 기본, 1 굵게, 2 정수(천 단위 쉼표), 3 소수 3자리
                    + "<numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"#,##0.000\"/></numFmts>"
                    + "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"맑은 고딕\"/></font><font><b/><sz val=\"11\"/><name val=\"맑은 고딕\"/></font></fonts>"
                    + "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill></fills>"
                    + "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>"
                    + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
                    + "<cellXfs count=\"4\">"
                    + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
                    + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>"
                    + "<xf numFmtId=\"3\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>"
                    + "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>"
                    + "</cellXfs><cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>");

            for (int i = 0; i < sheets.size(); i++) put(z, "xl/worksheets/sheet" + (i + 1) + ".xml", sheetXml(sheets.get(i))); // 시트들
        }
    }
}
