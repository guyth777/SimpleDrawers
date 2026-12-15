# SimpleDrawers (Paper 1.21.10)

## วิธีโหลดไฟล์ .jar อัตโนมัติผ่าน GitHub Actions (ไม่ต้องลงโปรแกรมใด ๆ)
1. สร้าง Repository ใหม่บน GitHub
2. อัปโหลดไฟล์ทั้งหมดในโฟลเดอร์นี้ขึ้นไป (ต้องมีโฟลเดอร์ `.github/workflows/build.yml` ด้วย)
3. ไปที่แท็บ **Actions** ของ Repository -> คลิกที่ Workflow ล่าสุด -> เลื่อนลงมาด้านล่างตรง **Artifacts** -> กดโหลด **SimpleDrawers-1.0.0** จะได้ไฟล์ `.jar` ทันที

## วิธี Build เองบนเครื่อง (หากมี JDK 21 + Maven)
```bash
mvn clean package
```
ไฟล์ `.jar` จะอยู่ที่ `target/SimpleDrawers-1.0.0.jar`
