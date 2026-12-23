package dev.reelmeter;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

public class StorageTest {
    public static void main(String[] args) {
        LocalDate day = LocalDate.of(2026,1,1);
        long[] stored = new long[5];
        Batch batch = new Batch((date,ms,views,sessions,streak) -> {
            stored[0]++;
            stored[1] += ms;
            stored[2] += views;
            stored[3] += sessions;
            stored[4] = streak;
        });
        Counter counter = new Counter(batch);
        for (long t=0; t<=30_000; t+=2000)
            counter.observe(day,t,-1,t == 6000);
        assert stored[0] == 0 && batch.pending(day) == 2;
        batch.flush();
        batch.flush();
        assert stored[0] == 1 && stored[1] == 30_000 && stored[2] == 2;
        assert stored[3] == 1 && stored[4] == 30_000 && batch.pending(day) == 0;
        counter.observe(day,32_000,-1,false);
        counter.observe(day.plusDays(1),34_000,-1,false);
        assert batch.pending(day.plusDays(1)) == 0;
        counter.observe(day.plusDays(1),36_000,-1,false);
        assert stored[0] == 2 && stored[4] == 32_000;
        batch.flush();
        assert stored[0] == 3 && stored[3] == 2 && stored[4] == 2000;

        Map<String,Object> rows = new HashMap<>();
        assert LogCsv.render(rows).lines().count() == 1;
        for (int i=0; i<515; i++)
            rows.put("row"+i%LogCsv.LIMIT,i+",91,90,,,false,false,15,2,1,true");
        rows.put("next",515L);
        rows.put("private","unrelated");
        String csv = LogCsv.render(rows);
        String[] lines = csv.split("\r\n");
        assert !csv.contains("unrelated") && lines.length == 513;
        assert lines[1].startsWith("3,") && lines[512].startsWith("514,");
        for (String line : lines) assert line.split(",",-1).length == 11;
        System.out.println("Batch and CSV tests passed");
    }
}
