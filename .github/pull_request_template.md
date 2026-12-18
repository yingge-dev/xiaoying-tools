## 改动与原因

<!-- 关联 issue；说明用户可见变化和不做的事情。 -->

## 验证证据

- [ ] 已运行 `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`
- [ ] 未做真机测试，或已在下方写明设备、系统、APK SHA-256、步骤和观察结果
- [ ] 涉及刷新率、Root 或主题字体的变化已补全 `docs/TESTING.md` 对应检查项

**设备验证（如未做请写“未做”）**

## 风险与待验收项

<!-- 哪些行为只通过了静态检查/模拟测试，仍需在 M332BF / Android 17 上确认？ -->

## 交接清单

- [ ] 新行为、限制和验证状态已更新到 `README.md` / `docs/HANDOFF.md`
- [ ] 版本号、`CHANGELOG.md`、升级说明（仅发布时需要）
- [ ] 未提交密钥、token、应用私有数据、字体或构建工具链
