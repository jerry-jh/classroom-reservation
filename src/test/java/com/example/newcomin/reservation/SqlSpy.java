package com.example.newcomin.reservation;

import org.hibernate.resource.jdbc.spi.StatementInspector;

// 테스트 전용: 지정한 작업이 같은 스레드에서 보낸 SQL 수를 센다.
// 1분마다 도는 진짜 스케줄러 스레드의 SQL은 섞이지 않는다.
// 켜는 법: spring.jpa.properties.hibernate.session_factory.statement_inspector=이 클래스 이름
public class SqlSpy implements StatementInspector {

    private static class State {
        int count;
        Runnable beforeSecondSql;
    }

    private static final ThreadLocal<State> CURRENT = new ThreadLocal<>();

    static int count(Runnable work) {
        return count(work, null);
    }

    // beforeSecondSql: 첫 SQL이 끝나고 두 번째 SQL을 보내기 직전에 끼워 넣을 일
    static int count(Runnable work, Runnable beforeSecondSql) {
        State state = new State();
        state.beforeSecondSql = beforeSecondSql;
        CURRENT.set(state);
        try {
            work.run();
            return state.count;
        } finally {
            CURRENT.remove();
        }
    }

    @Override
    public String inspect(String sql) {
        State state = CURRENT.get();
        if (state != null && ++state.count == 2 && state.beforeSecondSql != null) {
            state.beforeSecondSql.run();
        }
        return sql;
    }
}
