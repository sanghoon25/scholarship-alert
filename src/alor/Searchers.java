package alor;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;

public class Searchers { // 5개 알고리즘을 같은 방식으로 다루기 위한 묶음: 준비(prepare)와 탐색(firstIndexes)을 나누어 따로 잴 수 있다

    public interface Searcher { // 다섯 알고리즘이 함께 따르는 약속
        String name(); // 알고리즘 이름(출력용)
        void prepare(String[] keywords); // 준비 단계: 키워드 전체에 대한 보조 자료(LPS, LastPos, Trie 등)를 만든다
        void firstIndexes(String text, int[] first); // 글 하나에서 키워드마다 "처음 나타난 시작 위치"를 first[k]에 담는다(없으면 -1)
        long comparisons(); // 지금까지 센 비교 횟수
        void resetCounters(); // 비교 횟수를 0으로 되돌린다
        String extraInfo(); // 알고리즘별 참고 정보(해시 충돌 횟수, Trie 노드 수 등)
    }

    public static Searcher[] all() { // 실험에서 비교할 5개 알고리즘(번호 1~5와 같은 순서)
        return new Searcher[]{
                new BruteForceSearcher(), new KmpSearcher(), new RabinKarpSearcher(),
                new BoyerMoore2Searcher(), new AhoCorasickSearcher()
        };
    }

    public static class BruteForceSearcher implements Searcher { // 직선적 방법: 텍스트의 모든 위치에서 패턴을 처음부터 비교
        private String[] kw; // 키워드 목록
        private long cmp = 0; // 문자 비교 횟수

        public String name() { return "Brute Force"; } // 알고리즘 이름
        public long comparisons() { return cmp; } // 문자 비교 횟수
        public void resetCounters() { cmp = 0; } // 횟수 초기화
        public String extraInfo() { return ""; } // 참고 정보 없음

        public void prepare(String[] keywords) { // 준비할 것이 없다(키워드 목록만 보관)
            kw = keywords; // 키워드 목록 저장
        }

        public void firstIndexes(String text, int[] first) { // 키워드마다 텍스트를 처음부터 훑는다
            int n = text.length(); // 텍스트 길이 n
            long c = 0; // 이 글에서의 비교 횟수
            for (int k = 0; k < kw.length; k++) { // 키워드마다
                String p = kw[k]; // 이번 키워드
                int m = p.length(); // 키워드 길이 m
                first[k] = -1; // 아직 못 찾음
                for (int i = 0; i <= n - m; i++) { // 텍스트의 모든 시작 위치에서
                    int j = 0; // 패턴에서 비교 중인 위치
                    while (j < m) { // 패턴 끝까지
                        c++; // 문자 비교 1회
                        if (text.charAt(i + j) != p.charAt(j)) break; // 다르면 이 위치는 실패
                        j++; // 같으면 다음 문자로
                    }
                    if (j == m) { first[k] = i; break; } // 끝까지 일치하면 처음 위치를 기록하고 이 키워드는 끝
                }
            }
            cmp += c; // 비교 횟수 누적
        }
    }

    public static class KmpSearcher implements Searcher { // KMP: 최대 접두부 테이블(LPS)로 불일치 시 이동량을 늘린다
        private String[] kw; // 키워드 목록
        private int[][] lps; // 키워드별 LPS 테이블
        private long cmp = 0; // 문자 비교 횟수

        public String name() { return "KMP"; } // 알고리즘 이름
        public long comparisons() { return cmp; } // 문자 비교 횟수
        public void resetCounters() { cmp = 0; } // 횟수 초기화
        public String extraInfo() { return ""; } // 참고 정보 없음

        public void prepare(String[] keywords) { // 준비: 키워드마다 LPS 테이블 만들기
            kw = keywords; // 키워드 목록 저장
            lps = new int[keywords.length][]; // 테이블 자리
            for (int k = 0; k < keywords.length; k++) { // 키워드마다
                lps[k] = KMP.computeLPS(keywords[k]); // 조원이 만든 computeLPS를 그대로 사용
            }
        }

        public void firstIndexes(String text, int[] first) { // 키워드마다 텍스트를 한 번 훑는다
            int n = text.length(); // 텍스트 길이 n
            long c = 0; // 이 글에서의 비교 횟수
            for (int k = 0; k < kw.length; k++) { // 키워드마다
                String p = kw[k]; // 이번 키워드
                int m = p.length(); // 키워드 길이 m
                int[] t = lps[k]; // 이 키워드의 LPS 테이블
                first[k] = -1; // 아직 못 찾음
                int i = 0; // 텍스트 위치
                int j = 0; // 패턴 위치(지금까지 일치한 길이)
                while (i < n) { // 텍스트 끝까지
                    c++; // 문자 비교 1회
                    if (text.charAt(i) == p.charAt(j)) { // 문자가 같으면
                        i++; // 텍스트 위치 전진
                        j++; // 패턴 위치 전진
                        if (j == m) { first[k] = i - j; break; } // 패턴 전체가 일치하면 시작 위치를 기록하고 끝
                    } else if (j != 0) { // 다르고 일부는 일치하던 중이었다면
                        j = t[j - 1]; // 이미 일치한 앞부분 정보를 활용해 패턴만 되돌린다
                    } else { // 다르고 일치한 부분도 없다면
                        i++; // 텍스트 위치만 전진
                    }
                }
            }
            cmp += c; // 비교 횟수 누적
        }
    }

    public static class RabinKarpSearcher implements Searcher { // Rabin-Karp: 해시값이 같을 때만 문자를 비교(조원 코드와 같은 해시 설정)
        private static final int PRIME = 101; // 조원 코드와 같은 나누는 수 q
        private static final int D = 256; // 조원 코드와 같은 기수 d

        private String[] kw; // 키워드 목록
        private int[] patHash; // 키워드별 해시값
        private int[] hPow; // 키워드별 d^(m-1) mod q
        private long cmp = 0; // 문자 비교 횟수(해시가 같아서 확인할 때의 비교만 센다)
        private long collisions = 0; // 해시 충돌 횟수(해시는 같았지만 실제로는 다른 경우)

        public String name() { return "Rabin-Karp"; } // 알고리즘 이름
        public long comparisons() { return cmp; } // 문자 비교 횟수
        public void resetCounters() { cmp = 0; collisions = 0; } // 횟수 초기화
        public String extraInfo() { return "해시 충돌 " + String.format("%,d", collisions) + "회"; } // 참고 정보

        public void prepare(String[] keywords) { // 준비: 키워드마다 해시값과 d^(m-1) 계산
            kw = keywords; // 키워드 목록 저장
            patHash = new int[keywords.length]; // 해시값 자리
            hPow = new int[keywords.length]; // d^(m-1) 자리
            for (int k = 0; k < keywords.length; k++) { // 키워드마다
                String p = keywords[k]; // 이번 키워드
                int m = p.length(); // 키워드 길이 m
                int h = 1; // d^(m-1) mod q 계산용
                for (int i = 0; i < m - 1; i++) h = (h * D) % PRIME; // 곱해 나간다
                int ph = 0; // 키워드 해시값
                for (int i = 0; i < m; i++) ph = (D * ph + p.charAt(i)) % PRIME; // Horner 방법
                patHash[k] = ph; // 저장
                hPow[k] = h; // 저장
            }
        }

        public void firstIndexes(String text, int[] first) { // 키워드마다 텍스트를 한 번 훑는다
            int n = text.length(); // 텍스트 길이 n
            long c = 0; // 이 글에서의 문자 비교 횟수
            long col = 0; // 이 글에서의 해시 충돌 횟수
            for (int k = 0; k < kw.length; k++) { // 키워드마다
                String p = kw[k]; // 이번 키워드
                int m = p.length(); // 키워드 길이 m
                first[k] = -1; // 아직 못 찾음
                if (m > n) continue; // 텍스트가 더 짧으면 찾을 수 없다
                int ph = patHash[k]; // 키워드 해시값
                int h = hPow[k]; // d^(m-1) mod q
                int th = 0; // 첫 부분 스트링의 해시값
                for (int i = 0; i < m; i++) th = (D * th + text.charAt(i)) % PRIME; // 첫 m글자의 해시값
                for (int i = 0; i <= n - m; i++) { // 부분 스트링을 한 칸씩 밀면서
                    if (ph == th) { // 해시값이 같으면
                        int j = 0; // 문자를 하나씩 비교해서 진짜 같은지 확인
                        while (j < m) { // 패턴 끝까지
                            c++; // 문자 비교 1회
                            if (text.charAt(i + j) != p.charAt(j)) break; // 다르면 충돌
                            j++; // 같으면 다음 문자로
                        }
                        if (j == m) { first[k] = i; break; } // 진짜 일치하면 위치를 기록하고 끝
                        col++; // 중간에 달랐다면 해시 충돌
                    }
                    if (i < n - m) { // 다음 부분 스트링이 있다면
                        th = (D * (th - text.charAt(i) * h) + text.charAt(i + m)) % PRIME; // 점화식: 맨 앞 글자를 빼고 새 글자를 더한다
                        if (th < 0) th += PRIME; // 음수가 되면 q를 더해 보정
                    }
                }
            }
            cmp += c; // 비교 횟수 누적
            collisions += col; // 충돌 횟수 누적
        }
    }

    public static class BoyerMoore2Searcher implements Searcher { // 보이어-무어(Boyer-Moore2): 불일치 문자 방책 + 일치 접미부 방책
        private static final int SIGMA = 65536; // 알파벳 크기: Java char가 가질 수 있는 값 전체

        private String[] kw; // 키워드 목록
        private int[][] lp; // 키워드별 LastPos 배열
        private int[][] skip; // 키워드별 GoodSuffix 배열(skip[i]는 skip[i + 1]에 저장)
        private long cmp = 0; // 문자 비교 횟수

        public String name() { return "Boyer-Moore2"; } // 알고리즘 이름
        public long comparisons() { return cmp; } // 문자 비교 횟수
        public void resetCounters() { cmp = 0; } // 횟수 초기화
        public String extraInfo() { return ""; } // 참고 정보 없음

        public void prepare(String[] keywords) { // 준비: 키워드마다 LastPos와 GoodSuffix 만들기
            kw = keywords; // 키워드 목록 저장
            lp = new int[keywords.length][]; // LP 자리
            skip = new int[keywords.length][]; // skip 자리
            for (int k = 0; k < keywords.length; k++) { // 키워드마다
                char[] P = keywords[k].toCharArray(); // 패턴을 char 배열로
                lp[k] = lastPos(P, P.length); // 불일치 문자 방책용 LP 배열
                skip[k] = goodSuffix(P, P.length); // 일치 접미부 방책용 skip 배열
            }
        }

        public void firstIndexes(String text, int[] first) { // 키워드마다 텍스트를 훑는다
            int n = text.length(); // 텍스트 길이 n
            long c = 0; // 이 글에서의 비교 횟수
            for (int k = 0; k < kw.length; k++) { // 키워드마다
                String p = kw[k]; // 이번 키워드
                int m = p.length(); // 키워드 길이 m
                int[] LP = lp[k]; // 이 키워드의 LP
                int[] sk = skip[k]; // 이 키워드의 skip
                first[k] = -1; // 아직 못 찾음
                int j = 0; // 패턴을 텍스트에 맞춰 놓은 시작 위치
                while (j <= n - m) { // 패턴이 텍스트를 벗어나지 않는 동안
                    int i = m - 1; // 패턴의 맨 오른쪽 문자부터 비교(오른쪽 → 왼쪽)
                    while (i >= 0) { // 패턴을 오른쪽에서 왼쪽으로 훑으며
                        c++; // 문자 비교 1회
                        if (p.charAt(i) != text.charAt(j + i)) break; // 불일치가 나면 멈추고 i에 위치를 남긴다
                        i--; // 일치하면 한 칸 왼쪽으로
                    }
                    if (i == -1) { first[k] = j; break; } // 끝까지 일치하면 위치를 기록하고 끝
                    int badChar = i - LP[text.charAt(j + i)]; // 불일치 문자 방책 이동량(음수일 수 있다)
                    int goodSuf = sk[i + 1]; // 일치 접미부 방책 이동량
                    j += Math.max(goodSuf, badChar); // 두 이동량 중 큰 값만큼 이동
                }
            }
            cmp += c; // 비교 횟수 누적
        }

        private static int[] lastPos(char[] P, int m) { // 교안 LastPos: 문자별 마지막 출현 위치(없으면 -1)
            int[] LP = new int[SIGMA]; // |Σ| 크기로 할당
            Arrays.fill(LP, -1); // 모든 문자를 -1로 초기화
            for (int j = 0; j < m; j++) LP[P[j]] = j; // 패턴을 훑으며 마지막 위치를 기록
            return LP; // 완성된 LP 배열
        }

        private static int[] computeSP(char[] P, int m) { // 교안 ComputeSP: 최대 접두부 테이블
            int[] SP = new int[m]; // SP 테이블
            SP[0] = -1; // 길이 1인 문자열은 -1
            int k = -1; // 현재까지 일치한 접두부의 마지막 위치
            for (int j = 1; j <= m - 1; j++) { // P[1]부터 P[m-1]까지
                while (k >= 0 && P[k + 1] != P[j]) k = SP[k]; // 불일치하면 더 짧은 접두부로 후퇴
                if (P[k + 1] == P[j]) k++; // 일치하면 접두부 길이 증가
                SP[j] = k; // 기록
            }
            return SP; // 완성된 SP
        }

        private static int[] goodSuffix(char[] P, int m) { // 교안 GoodSuffix: 일치 접미부 방책의 이동량 배열
            char[] PR = new char[m]; // 역순 패턴
            for (int x = 0; x < m; x++) PR[x] = P[m - 1 - x]; // PR = reverse(P)
            int[] SP = computeSP(PR, m); // 역순 패턴의 SP 테이블
            int[] sk = new int[m + 1]; // skip[-1..m-1]을 한 칸 밀어서 저장
            for (int i = -1; i <= m - 1; i++) sk[i + 1] = m - 1 - SP[m - 1]; // 이동량1로 초기화
            for (int k = 0; k <= m - 1; k++) { // 역순 패턴의 각 위치 k에 대해
                int i = m - 1 - SP[k] - 1; // 일치한 접미부 바로 앞의 불일치 위치
                if (sk[i + 1] > k - SP[k]) sk[i + 1] = k - SP[k]; // 더 작은 이동량으로 교체
            }
            return sk; // 완성된 skip 배열
        }
    }

    public static class AhoCorasickSearcher implements Searcher { // Aho-Corasick: Trie + 실패 링크로 모든 키워드를 텍스트 한 번만 훑으며 찾는다
        private static class Node { // Trie의 노드 하나 = 키워드들의 접두부 하나
            final Map<Character, Node> next = new HashMap<>(); // 자식 노드: 다음 글자 → 노드
            Node fail; // 실패 링크
            Node dictLink; // 출력 링크: 실패 링크를 따라가며 처음 만나는 "키워드의 끝 노드"
            int id = -1; // 이 노드에서 끝나는 키워드 번호(없으면 -1)
            int depth = 0; // 루트에서 이 노드까지의 글자 수
        }

        private Node root; // Trie의 루트
        private int nodeCount = 0; // Trie 노드 수
        private int keywordCount = 0; // 키워드 수
        private long cmp = 0; // 상태 전이 시도 횟수

        public String name() { return "Aho-Corasick"; } // 알고리즘 이름
        public long comparisons() { return cmp; } // 상태 전이 시도 횟수
        public void resetCounters() { cmp = 0; } // 횟수 초기화
        public String extraInfo() { return "Trie 노드 " + nodeCount + "개"; } // 참고 정보

        public void prepare(String[] keywords) { // 준비: Trie 구성 + 실패 링크 구성
            root = new Node(); // 새 Trie 시작
            nodeCount = 1; // 루트 포함
            keywordCount = keywords.length; // 키워드 수 저장
            for (int k = 0; k < keywords.length; k++) { // 1단계: 키워드를 하나씩 Trie에 넣는다
                Node cur = root; // 루트에서 출발
                String w = keywords[k]; // 이번 키워드
                for (int i = 0; i < w.length(); i++) { // 키워드의 글자를 앞에서부터 따라가며
                    char ch = w.charAt(i); // 현재 글자
                    Node nx = cur.next.get(ch); // 이 글자로 가는 길이 있는지 확인
                    if (nx == null) { // 없으면
                        nx = new Node(); // 새 노드를 만들고
                        nx.depth = cur.depth + 1; // 깊이는 부모보다 1 크다
                        cur.next.put(ch, nx); // 길을 연결
                        nodeCount++; // 노드 수 증가
                    }
                    cur = nx; // 다음 노드로 이동(이미 있는 접두부는 공유)
                }
                cur.id = k; // 마지막 노드에 키워드 번호를 표시
            }
            Queue<Node> queue = new ArrayDeque<>(); // 2단계: BFS 큐(얕은 노드부터 처리)
            root.fail = root; // 루트의 실패 링크는 자기 자신
            for (Node child : root.next.values()) { // 깊이 1 노드들은
                child.fail = root; // 실패하면 루트로
                queue.add(child); // 큐에 넣는다
            }
            while (!queue.isEmpty()) { // 큐가 빌 때까지
                Node u = queue.poll(); // 한 노드를 꺼낸다
                for (Map.Entry<Character, Node> e : u.next.entrySet()) { // u의 자식 v(글자 ch로 연결)마다
                    char ch = e.getKey(); // 자식으로 가는 글자
                    Node v = e.getValue(); // 자식 노드
                    Node f = u.fail; // v의 실패 링크 후보는 u의 실패 링크에서 출발
                    while (f != root && !f.next.containsKey(ch)) f = f.fail; // ch로 갈 수 없으면 더 짧은 접미부로 후퇴
                    Node target = f.next.get(ch); // f에서 ch로 갈 수 있는 노드
                    v.fail = (target != null && target != v) ? target : root; // 있으면 그 노드, 없으면 루트
                    v.dictLink = (v.fail.id >= 0) ? v.fail : v.fail.dictLink; // 실패 링크 노드가 키워드 끝이면 그 노드, 아니면 그 노드의 출력 링크를 물려받는다
                    queue.add(v); // 자식도 큐에 넣는다
                }
            }
        }

        public void firstIndexes(String text, int[] first) { // 글 하나를 한 번만 훑으며 모든 키워드를 함께 찾는다
            Arrays.fill(first, -1); // 모든 키워드를 "아직 못 찾음"으로 시작
            int remaining = keywordCount; // 아직 못 찾은 키워드 수
            long c = 0; // 이 글에서의 상태 전이 시도 횟수
            Node state = root; // 현재 상태
            for (int i = 0; i < text.length(); i++) { // 텍스트를 왼쪽에서 오른쪽으로 한 글자씩
                char ch = text.charAt(i); // 이번에 읽은 글자
                while (true) { // 이 글자로 갈 수 있는 상태를 찾을 때까지
                    c++; // 상태 전이 시도 1회
                    Node nx = state.next.get(ch); // 현재 상태에서 ch로 가는 길 확인
                    if (nx != null) { state = nx; break; } // 길이 있으면 이동하고 다음 글자로
                    if (state == root) break; // 이미 루트면 더 후퇴할 곳이 없다
                    state = state.fail; // 길이 없으면 실패 링크로 후퇴(텍스트 위치는 그대로)
                }
                Node out = (state.id >= 0) ? state : state.dictLink; // 이 위치에서 끝나는 키워드 노드(없으면 null)
                while (out != null) { // 이 위치에서 끝나는 키워드를 모두 보고
                    if (first[out.id] == -1) { // 이 키워드를 처음 발견했다면
                        first[out.id] = i - out.depth + 1; // 시작 위치 = 현재 위치 - 길이 + 1
                        remaining--; // 남은 키워드 수 감소
                    }
                    out = out.dictLink; // 출력 링크를 따라 다음 키워드로
                }
                if (remaining == 0) break; // 전부 찾았다면 더 읽을 필요가 없다
            }
            cmp += c; // 상태 전이 시도 횟수 누적
        }
    }
}
