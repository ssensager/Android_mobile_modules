package com.example.lab7.coach;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import java.util.List;

@Dao
public interface DialogDao {
    @androidx.room.Update void update(Turn turn);
    @Insert void insert(Turn turn);
    @Query("SELECT * FROM dialog ORDER BY id")
    LiveData<List<Turn>> observe();
    @Query("SELECT * FROM dialog WHERE offline = 0 ORDER BY id DESC LIMIT 4")
    List<Turn> recent();
    @Query("DELETE FROM dialog") void clear();
}
