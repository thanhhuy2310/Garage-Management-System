SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF COL_LENGTH('dbo.CaLamKyThuatVien','IsActive') IS NULL
    ALTER TABLE dbo.CaLamKyThuatVien ADD IsActive bit NOT NULL
        CONSTRAINT DF_CaLam_IsActive DEFAULT (0) WITH VALUES;

DECLARE @Morning int, @Afternoon int;
SELECT TOP (1) @Morning=Id FROM dbo.CaLamKyThuatVien
WHERE TenCa=N'Ca sáng' ORDER BY CASE WHEN BatDau='08:00' AND KetThuc='12:00' THEN 0 ELSE 1 END,Id;
IF @Morning IS NULL
BEGIN
    INSERT dbo.CaLamKyThuatVien(TenCa,BatDau,KetThuc,IsActive) VALUES(N'Ca sáng','08:00','12:00',0);
    SET @Morning=CONVERT(int,SCOPE_IDENTITY());
END;

SELECT TOP (1) @Afternoon=Id FROM dbo.CaLamKyThuatVien
WHERE TenCa=N'Ca chiều' ORDER BY CASE WHEN BatDau='13:00' THEN 0 ELSE 1 END,Id;
IF @Afternoon IS NULL
BEGIN
    INSERT dbo.CaLamKyThuatVien(TenCa,BatDau,KetThuc,IsActive) VALUES(N'Ca chiều','13:00','19:00',0);
    SET @Afternoon=CONVERT(int,SCOPE_IDENTITY());
END;

-- Appointment hours are 08:00–18:30. The afternoon shift also covers the old 17:00–19:00 shift.
UPDATE dbo.CaLamKyThuatVien SET TenCa=N'Ca sáng',BatDau='08:00',KetThuc='12:00' WHERE Id=@Morning;
UPDATE dbo.CaLamKyThuatVien SET TenCa=N'Ca chiều',BatDau='13:00',KetThuc='19:00' WHERE Id=@Afternoon;

DECLARE @Remap TABLE(OldId int PRIMARY KEY, NewId int NOT NULL);
INSERT @Remap(OldId,NewId)
SELECT Id,CASE WHEN BatDau < '12:00' THEN @Morning ELSE @Afternoon END
FROM dbo.CaLamKyThuatVien WHERE Id NOT IN(@Morning,@Afternoon);

DELETE l
FROM dbo.LichLamKyThuatVien l
JOIN @Remap m ON m.OldId=l.MaCa
WHERE EXISTS (
    SELECT 1 FROM dbo.LichLamKyThuatVien existing
    WHERE existing.MaKyThuatVien=l.MaKyThuatVien AND existing.Ngay=l.Ngay AND existing.MaCa=m.NewId
);
UPDATE l SET MaCa=m.NewId
FROM dbo.LichLamKyThuatVien l JOIN @Remap m ON m.OldId=l.MaCa;

UPDATE dbo.CaLamKyThuatVien SET IsActive=0 WHERE Id NOT IN(@Morning,@Afternoon);
UPDATE dbo.CaLamKyThuatVien SET IsActive=1 WHERE Id IN(@Morning,@Afternoon);

IF NOT EXISTS(SELECT 1 FROM sys.indexes WHERE object_id=OBJECT_ID('dbo.CaLamKyThuatVien') AND name='UX_CaLam_ActiveName')
    CREATE UNIQUE INDEX UX_CaLam_ActiveName ON dbo.CaLamKyThuatVien(TenCa) WHERE IsActive=1;

EXEC(N'CREATE OR ALTER TRIGGER dbo.TRG_CaLam_MaxTwoActive ON dbo.CaLamKyThuatVien AFTER INSERT,UPDATE AS
BEGIN
    SET NOCOUNT ON;
    IF (SELECT COUNT(*) FROM dbo.CaLamKyThuatVien WHERE IsActive=1)>2
        THROW 51020, ''Chỉ được có tối đa hai ca làm việc đang hoạt động.'', 1;
END;');

COMMIT;
