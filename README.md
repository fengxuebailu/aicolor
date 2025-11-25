# AI线稿着色工具

一个简单易用的AI驱动线稿自动着色应用。只需导入你的黑白线稿，AI就会自动生成彩色版本！

## ✨ 功能特性

- 📂 **导入图片** - 支持PNG、JPG、JPEG等多种格式
- ✨ **AI自动着色** - 使用Replicate的AI模型进行智能着色
- 🎨 **图像调整** - 亮度、对比度、饱和度调整
- 💾 **导出结果** - 保存着色后的图片

## 🚀 快速开始

### 前置要求
- Java 17+
- Maven 3.6+
- Replicate API Token (免费获取: https://replicate.com/)

### 安装和运行

#### 方式1：直接运行
```bash
./mvnw clean javafx:run
```

#### 方式2：打包后运行
```bash
./mvnw clean package
java -jar target/aicolorizer-1.0-SNAPSHOT.jar
```

## 📖 使用说明

### 基本工作流程

1. **启动应用**
   - 运行应用，界面加载

2. **配置API Token** (首次使用)
   - 点击 ⚙️ **配置**
   - 输入你的 Replicate API Token
   - 点击确认保存

3. **导入图片**
   - 点击 📂 **导入线稿**
   - 选择一个黑白线稿图片
   - 原始图片显示在左侧

4. **AI着色**
   - 点击 ✨ **AI着色**
   - 等待处理（通常10-30秒）
   - 着色结果显示在左侧，替换原始图片
   - 可以看到着色进度

5. **调整（可选）**
   - 在右侧面板使用滑块调整：
     * 亮度 - 增加/减少整体亮度
     * 对比度 - 调整色彩对比
     * 饱和度 - 调整颜色饱和程度
   - 点击 🔄 **重置调整** 恢复原始

6. **导出**
   - 点击 💾 **导出**
   - 图片保存到下载文件夹
   - 日志显示保存位置

## 🎨 界面说明

### 顶部菜单栏（蓝色）
- 📂 导入线稿 - 导入图片
- ↶ 撤销 / ↷ 重做 - 恢复/重复操作
- ✨ AI着色 - 启动AI着色（禁用状态=未导入图片）
- 💾 导出 - 保存结果（禁用状态=无着色结果）
- ⚙️ 配置 - 设置API Token
- 状态指示 - 显示当前操作状态

### 左侧预览区（灰色）
- **📄 原始线稿** - 导入的原始图片预览
- **✨ AI着色结果** - 着色后的最终效果

### 右侧控制面板（灰色）
- **🎨 编辑工具** - 笔刷、橡皮、清空（仅显示，当前版本不可用）
- **🎨 颜色** - 颜色选择器
- **🖌️ 笔刷参数** - 笔刷参数（大小、硬度、透明度）
- **⚡ 图像调整** - 图像调整滑块（亮度、对比度、饱和度）
- **📋 信息** - 坐标显示和操作日志

### 底部（浅蓝色）
- 进度条 - AI着色时显示进度

## 🔑 获取Replicate API Token

1. 访问 https://replicate.com/
2. 免费注册账户
3. 进入 Account Settings → API Token
4. 复制你的 API Token
5. 在应用中点击 ⚙️ 配置，粘贴Token

## 🎯 使用示例

### 场景1：为手绘线稿着色
```
1. 点击 📂 导入线稿
2. 选择你手绘的黑白线稿
3. 点击 ✨ AI着色
4. 等待完成
5. 点击 💾 导出保存
```

### 场景2：调整着色颜色
```
1. 着色完成后
2. 在右侧调整滑块：
   - 提高饱和度 → 颜色更鲜艳
   - 提高亮度 → 整体更亮
   - 提高对比度 → 颜色对比更明显
3. 点击 💾 导出保存最终版本
```

## ⚙️ 系统要求

| 项目 | 要求 |
|------|------|
| Java | 17+ |
| 内存 | 2GB+ |
| 磁盘 | 100MB+ |
| 网络 | 需要网络连接（用于AI着色） |

## 📝 注意事项

1. **图片格式** - 支持PNG、JPG、JPEG、BMP等常见格式
2. **图片大小** - 建议 512×512 - 2048×2048 像素
3. **线稿质量** - 线条清晰的黑白线稿效果最佳
4. **处理时间** - AI着色通常需要10-30秒
5. **API限制** - Replicate免费账户每月有调用限制

## 🐛 故障排除

### 问题1：无法导入图片
- 检查文件格式（PNG、JPG等）
- 确保文件不被其他程序占用
- 检查文件路径中是否有特殊字符

### 问题2：AI着色失败
- 检查网络连接
- 验证API Token是否正确
- 确保Replicate账户有可用额度
- 查看日志了解具体错误

### 问题3：界面加载很慢
- 检查网络连接速度
- 关闭其他大型应用
- 重启应用

### 问题4：图片调整不生效
- 确保已导入图片
- 调整滑块后等待几秒让系统处理
- 点击 🔄 重置调整后重新调整

## 🔧 开发信息

### 项目结构
```
src/main/java/com/example/aicolorizer/
├── MainApplication.java           # 应用入口
├── ColorizerControllerV2.java     # UI控制器
├── engine/                        # 绘图引擎（高级功能）
├── service/                       # 服务类
│   ├── FileService.java          # 文件操作
│   ├── ImageEditService.java     # 图像处理
│   └── ReplicateService.java     # AI着色API
└── model/
    └── ColorizerProject.java     # 项目数据模型
```

### 主要类

- **ColorizerControllerV2** - UI逻辑控制器
- **ReplicateService** - Replicate API集成
- **ImageEditService** - 图像处理（亮度、对比度等）
- **FileService** - 文件导入导出

## 📄 许可证

MIT License

## 🤝 贡献

欢迎提交Issue和Pull Request！

## 📞 支持

有问题？请查看：
- 📖 [使用文档](./QUICK_START.md)
- 🐛 [GitHub Issues](https://github.com/yourusername/aicolorizer/issues)
- 💬 [讨论区](https://github.com/yourusername/aicolorizer/discussions)

---

**祝你创意满满！** 🎨✨

Made with ❤️ using JavaFX and Replicate AI
