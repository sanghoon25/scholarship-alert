package alor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class MiniJson { // 외부 라이브러리(Gson) 없이 쓰는 작은 JSON 읽기 도구: 객체는 Map, 배열은 List, 문자열은 String, 숫자는 Double로 돌려준다

    private final String s; // JSON 전체 글자
    private int p = 0; // 지금 읽는 위치

    private MiniJson(String s) { this.s = s; } // 글자를 받는다

    static Object parse(String text) { // JSON 글자를 읽어 객체로 만든다
        MiniJson j = new MiniJson(text); // 읽기 도구
        j.ws(); // 앞 공백 건너뛰기(BOM 포함)
        return j.value(); // 값 하나를 읽는다
    }

    private void ws() { // 공백을 건너뛴다
        while (p < s.length() && (Character.isWhitespace(s.charAt(p)) || s.charAt(p) == '﻿')) p++; // 공백이면 다음 글자로
    }

    private Object value() { // 값 하나를 읽는다
        ws(); // 공백 건너뛰기
        char c = s.charAt(p); // 첫 글자로 종류를 구분한다
        if (c == '{') return object(); // 객체
        if (c == '[') return array(); // 배열
        if (c == '"') return string(); // 문자열
        if (s.startsWith("true", p)) { p += 4; return Boolean.TRUE; } // true
        if (s.startsWith("false", p)) { p += 5; return Boolean.FALSE; } // false
        if (s.startsWith("null", p)) { p += 4; return null; } // null
        int st = p; // 숫자 시작
        while (p < s.length() && ",}] \n\r\t".indexOf(s.charAt(p)) < 0) p++; // 구분 글자 전까지
        return Double.parseDouble(s.substring(st, p)); // 숫자
    }

    private Map<String, Object> object() { // { "키": 값, ... }
        Map<String, Object> m = new LinkedHashMap<>(); // 결과
        p++; // '{' 건너뛰기
        ws();
        if (s.charAt(p) == '}') { p++; return m; } // 빈 객체
        while (true) { // 키-값을 반복해서 읽는다
            ws();
            String k = string(); // 키
            ws();
            p++; // ':' 건너뛰기
            m.put(k, value()); // 값
            ws();
            if (s.charAt(p++) == '}') return m; // '}'이면 끝, ','이면 계속
        }
    }

    private List<Object> array() { // [ 값, ... ]
        List<Object> l = new ArrayList<>(); // 결과
        p++; // '[' 건너뛰기
        ws();
        if (s.charAt(p) == ']') { p++; return l; } // 빈 배열
        while (true) { // 값을 반복해서 읽는다
            l.add(value()); // 값
            ws();
            if (s.charAt(p++) == ']') return l; // ']'이면 끝, ','이면 계속
        }
    }

    private String string() { // "문자열" (이스케이프 처리 포함)
        p++; // 여는 따옴표 건너뛰기
        StringBuilder sb = new StringBuilder(); // 결과
        while (true) { // 닫는 따옴표까지
            char c = s.charAt(p++); // 글자 하나
            if (c == '"') break; // 끝
            if (c != '\\') { sb.append(c); continue; } // 일반 글자
            char e = s.charAt(p++); // 이스케이프 글자
            switch (e) {
                case 'n': sb.append('\n'); break; // 줄바꿈
                case 't': sb.append('\t'); break; // 탭
                case 'r': sb.append('\r'); break; // 캐리지 리턴
                case 'b': sb.append('\b'); break; // 백스페이스
                case 'f': sb.append('\f'); break; // 폼 피드
                case 'u': sb.append((char) Integer.parseInt(s.substring(p, p + 4), 16)); p += 4; break; // 유니코드 \\uXXXX
                default: sb.append(e); break; // \\" \\\\ \\/ 등
            }
        }
        return sb.toString(); // 완성된 문자열
    }
}
