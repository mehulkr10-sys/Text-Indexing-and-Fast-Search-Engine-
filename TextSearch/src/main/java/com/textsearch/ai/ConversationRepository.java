package com.textsearch.ai;

import com.textsearch.database.DatabaseManager;
import java.sql.SQLException;
import java.util.*;

public final class ConversationRepository {
    private final DatabaseManager db;
    public ConversationRepository(DatabaseManager db) { this.db=db; }
    public void append(String session,String question,String answer) throws SQLException {
        db.execute(c -> {
            try(var st=c.prepareStatement("INSERT INTO conversation_turns(session,question,answer) VALUES (?,?,?)")) {
                st.setString(1,session); st.setString(2,question); st.setString(3,answer); st.executeUpdate();
            }
            return null;
        });
    }
    public List<String> sessions() throws SQLException {
        return db.execute(c -> {
            var result=new ArrayList<String>();
            try(var st=c.createStatement(); var rs=st.executeQuery("SELECT session FROM conversation_turns GROUP BY session ORDER BY MAX(id) DESC")) {
                while(rs.next()) result.add(rs.getString(1));
            }
            return result;
        });
    }
    public String transcript(String session,int count) throws SQLException {
        return db.execute(c -> {
            var text=new StringBuilder();
            try(var st=c.prepareStatement("SELECT question,answer FROM (SELECT * FROM conversation_turns WHERE session=? ORDER BY id DESC LIMIT ?) ORDER BY id")) {
                st.setString(1,session); st.setInt(2,count);
                try(var rs=st.executeQuery()) {
                    while(rs.next()) text.append("Question: ").append(rs.getString(1)).append("\n\n").append(rs.getString(2)).append("\n\n");
                }
            }
            return text.toString();
        });
    }
    public void clear(String session) throws SQLException {
        db.execute(c -> {
            try(var st=c.prepareStatement("DELETE FROM conversation_turns WHERE session=?")) {
                st.setString(1,session); st.executeUpdate();
            }
            return null;
        });
    }
}
