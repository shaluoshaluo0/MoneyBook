"""避免测试未被发现或被跳过时误判成功。"""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

mode = sys.argv[1]
directory, required = {
    "jvm": ("test-results/testDebugUnitTest", {"BackupScheduleTest": 1, "BackupTest": 2, "BillCsvTest": 5, "CsvExportTest": 2, "MoneyBookFoundationTest": 6, "EntryPeriodTest": 7, "StatisticsTest": 5}),
    "room": ("outputs/androidTest-results/connected", {
        "ExchangeTest": 9, "ManagementUiTest": 13, "StatisticsUiTest": 4, "LedgerRepositoryTest": 9, "MigrationTest": 5, "UpgradePersistenceTest": 1,
        "TransactionFormUiTest": 11, "StageTwoUiTest": 9, "StatisticsChartsTest": 3, "ChartPlaybackTest": 2,
    }),
}["jvm" if mode == "release" else mode]
if mode == "release":
    directory = "test-results/testReleaseUnitTest"

passed = set()
for report in (Path("app/build") / directory).rglob("TEST-*.xml"):
    for case in ET.parse(report).iter("testcase"):
        name = (case.attrib["classname"].split(".")[-1], case.attrib["name"])
        if any(child.tag in {"failure", "error", "skipped"} for child in case):
            sys.exit(f"测试未通过：{name}")
        passed.add(name)
        print("通过", *name)
for suite, minimum in required.items():
    if sum(cls == suite for cls, _ in passed) < minimum:
        sys.exit(f"{suite} 未执行足够的测试，至少应有 {minimum} 项")
mandatory = ({("ExchangeTest", "failedDirectoryResetRollsBackRestoreAndClear"),
              ("ExchangeTest", "safetyCopyGatesClearAndRepeatedRestore")} if mode == "room" else
             {("BackupTest", "acceptedProducersRoundTrip"), ("BackupTest", "rejectBadMetadataBeforeReplacement")})
mandatory.update({("ExchangeTest", "simpleExportFailureAndReimport"),
                  ("ExchangeTest", "expiredGrantRetriesWithoutAdvancingSuccess")} if mode == "room" else
                 {("CsvExportTest", name) for name in ("simpleSignedParentAndEscaping", "simpleDatesReadBack",
                    "simpleDoesNotConvertOrIncludeForeignCurrency", "simpleBulk")})
if mandatory - passed:
    sys.exit(f"回归测试缺项：{mandatory - passed}")
minimum_total = 80 if mode == "room" else 42
if len(passed) < minimum_total:
    sys.exit(f"实际通过 {len(passed)} 项，至少需要 {minimum_total} 项")
print(f"共通过 {len(passed)} 项测试")
