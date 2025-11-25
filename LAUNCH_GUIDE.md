# 🎨 AI Colorizer - 启动指南

## 📖 快速开始

本项目包含两个独立的应用：
1. **🖌️ 绘图应用** - 专业级绘图编辑器（Drawing Application）
2. **✨ 着色应用** - AI 自动着色工具（Colorizer Application）

---

## 🖌️ 启动绘图应用

### 方式 1：双击批处理文件（推荐）
```
run-drawing.bat
```

直接双击项目根目录下的 `run-drawing.bat` 文件即可启动绘图应用。

### 方式 2：使用命令行
```bash
mvnw.cmd clean javafx:run@drawing
```

或者使用简写：
```bash
mvnw javafx:run@drawing
```

---

## ✨ 启动着色应用

### 方式 1：双击批处理文件（推荐）
```
run-colorizer.bat
```

直接双击项目根目录下的 `run-colorizer.bat` 文件即可启动着色应用。

### 方式 2：使用命令行
```bash
mvnw.cmd clean javafx:run
```

或者使用简写：
```bash
mvnw javafx:run
```

---

## 🎯 工作流程

### 完整的绘画 + 着色流程

1. **启动绘图应用**
   - 运行 `run-drawing.bat`
   - 或执行 `mvnw javafx:run@drawing`

2. **在绘图应用中创建线稿**
   - 使用左侧工具栏选择笔刷
   - 选择颜色
   - 在画布上绘画
   - 点击"💾 导出为PNG"保存或"✨ 导出到着色模块"直接导出

3. **启动着色应用**
   - 运行 `run-colorizer.bat`
   - 或执行 `mvnw javafx:run`

4. **在着色应用中导入线稿**
   - 点击"📂 导入线稿"
   - 选择刚才导出的PNG文件
   - 点击"✨ AI着色"
   - 等待处理（通常10-30秒）

5. **调整和导出**
   - 使用右侧滑块调整亮度、对比度、饱和度
   - 点击"💾 导出"保存最终作品

---

## 📁 项目结构

```
AiColorizer/
├── run-drawing.bat              # 启动绘图应用的快捷方式
├── run-colorizer.bat            # 启动着色应用的快捷方式
├── LAUNCH_GUIDE.md              # 本文件
├── README.md                    # 项目说明
├── DRAWING_MODULE_DESIGN.md     # 绘图模块设计文档
├── DRAWING_QUICK_REFERENCE.md   # 绘图快速参考
├── pom.xml                      # Maven 配置
├── mvnw / mvnw.cmd              # Maven 包装脚本
└── src/
    └── main/
        ├── java/com/example/aicolorizer/
        │   ├── DrawingApplication.java          # 绘图应用入口
        │   ├── DrawingAppController.java        # 绘图应用控制器
        │   ├── MainApplication.java             # 着色应用入口
        │   ├── ColorizerControllerV2.java       # 着色应用控制器
        │   ├── service/                         # 服务层
        │   ├── engine/                          # 绘图引擎
        │   └── model/                           # 数据模型
        └── resources/com/example/aicolorizer/
            ├── drawing-app.fxml                 # 绘图应用UI
            ├── colorizer-view-v2.fxml           # 着色应用UI
            └── colorizer-theme.css              # 主题样式
```

---

## 🖌️ 绘图应用功能

### 顶部菜单栏
- **📁 新建** - 创建空白画布
- **📂 打开** - 打开现有图片
- **💾 保存** - 保存项目文件
- **↶ 撤销** - 撤销上一步操作
- **↷ 重做** - 重做已撤销的操作
- **✨ 导出到着色模块** - 导出线稿到着色应用
- **💾 导出为PNG** - 导出为PNG图片文件
- **🔍+ 放大** - 放大画布
- **🔍- 缩小** - 缩小画布
- **适应屏幕** - 调整画布到适配屏幕大小

### 左侧工具栏
- **🖌️ 笔刷** - 选择笔刷类型（14种）
- **🎨 颜色** - 选择绘画颜色
- **⚙️ 参数** - 调整笔刷大小、硬度、透明度
- **📑 图层** - 图层管理
- **📋 日志** - 操作日志

### 快捷键
| 快捷键 | 功能 |
|--------|------|
| P | 铅笔 |
| B | 圆形笔 |
| E | 橡皮 |
| Ctrl+Z | 撤销 |
| Ctrl+Y | 重做 |
| Ctrl+N | 新建 |
| Ctrl+O | 打开 |
| Ctrl+S | 保存 |

更多快捷键请参考 `DRAWING_QUICK_REFERENCE.md`

---

## ✨ 着色应用功能

### 基本操作
1. **导入线稿** - 点击"📂 导入线稿"选择PNG/JPG文件
2. **AI着色** - 点击"✨ AI着色"使用AI自动着色
3. **图像调整** - 调整亮度、对比度、饱和度
4. **导出** - 点击"💾 导出"保存最终作品

### 所需配置
- **Replicate API Token** - 首次使用需在"⚙️ 配置"中输入API Token
- 获取方式：https://replicate.com/

---

## 🐛 常见问题

### Q: 无法启动应用
**A:**
- 确保安装了 Java 17+
- 尝试手动运行：`mvnw clean javafx:run@drawing`
- 检查网络连接

### Q: 绘图应用启动但没有显示工具栏
**A:**
- 确保 `DrawingAppController.java` 文件存在
- 尝试重新编译：`mvnw clean compile`
- 查看控制台日志了解具体错误

### Q: 着色功能不工作
**A:**
- 检查 Replicate API Token 是否正确
- 确保网络连接正常
- 查看日志了解具体错误信息

### Q: 如何同时运行两个应用
**A:**
- 打开两个命令行窗口
- 分别运行两个启动命令
- 或同时打开两个 .bat 文件

---

## 📚 详细文档

- **绘图模块设计** - 见 `DRAWING_MODULE_DESIGN.md`
- **快速参考卡** - 见 `DRAWING_QUICK_REFERENCE.md`
- **着色模块说明** - 见 `README.md`

---

## ✅ 系统要求

| 项目 | 要求 |
|------|------|
| Java | 17+ |
| 内存 | 2GB+ |
| 磁盘 | 200MB+ |
| 操作系统 | Windows / macOS / Linux |

---

## 🎓 提示

### 获得最佳体验
1. 建议使用至少 1920×1080 的屏幕分辨率
2. 绘图时使用数位笔或触控笔能获得更好效果
3. 导出PNG前建议保存项目文件（用于后续编辑）

### 性能优化
- 绘图时图层不超过 50 个可获得最佳性能
- 画布建议分辨率：1024×768 - 2048×2048
- 如感觉卡顿，尝试减少撤销历史步数

---

**最后更新**: 2025-11-25
**版本**: 1.0

祝你创意满满！🎨✨
