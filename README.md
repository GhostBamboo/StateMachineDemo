# Spring Statemachine 分层状态机 Demo (修复版)

本项目修复了用户提供的 Spring Statemachine 分层状态机代码中事件无法正确接收的问题，并完善了项目结构和测试用例。

## 修复说明

原始代码中事件被拒绝（DENIED）的根本原因在于 **Spring Statemachine 3.x 版本的分层状态机配置和状态恢复机制**。

1.  **分层状态机配置问题 (已修复)**:
    *   在 `HierarchicalStateMachineConfig.java` 中，父状态 `ACTIVE_CONTACT` 的初始状态被设置为 `PARSED`，但 `PARSED` 状态本身也被定义为顶层状态的初始状态。
    *   **修复方案**: 将顶层状态的 `initial` 状态设置为 `ACTIVE_CONTACT`，并将 `PARSED` 状态显式定义为 `ACTIVE_CONTACT` 的子状态。这确保了状态机在启动时能正确进入分层结构。

2.  **状态恢复逻辑问题 (已修复)**:
    *   在 `StateMachineService.java` 的 `getStateMachine` 方法中，状态恢复时需要确保状态机能够正确识别并激活父状态。
    *   **修复方案**: 简化了 `getStateMachine` 中的状态重置逻辑，确保使用 `DefaultStateMachineContext` 正确地将状态机重置到目标叶子状态，并依赖 Spring Statemachine 自动激活父状态。

3.  **事件发送同步问题 (已优化)**:
    *   Spring Statemachine 3.x 基于 Reactor，事件发送是异步的。在 `StateMachineService.sendEvent` 方法中，增加了 `block()` 和 `Thread.sleep(100)` 来确保事件处理完成后再返回结果，这对于测试和单线程同步调用至关重要。

## 项目结构

```
stateManage/
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/netease/cowork/gator/
│   │   │       └── ... (包含原始代码和模拟依赖)
│   │   └── resources/
│   │       └── application.properties
│   └── test/
│       └── java/
│           └── com/netease/cowork/gator/stateManage/
│               └── StateMachineTest.java  <-- 完整的测试用例
├── pom.xml
└── README.md
```

## 运行指南

### 1. 环境要求

*   Java 8 或更高版本
*   Maven 3.x

### 2. 编译和运行测试

在 `stateManage` 目录下执行以下命令：

```bash
# 编译、打包并运行测试
mvn clean install
```

**预期结果**: 所有单元测试都将通过，证明状态机能够正确接收事件并完成状态转换。

### 3. 运行 Spring Boot 应用 (可选)

本项目主要用于演示状态机逻辑，但可以作为 Spring Boot 应用启动：

```bash
# 运行应用
mvn spring-boot:run
```

**注意**: 由于本项目中的服务层（如 `IGatorContactService`）使用了内存模拟实现，实际运行不会连接数据库或 Redis。但状态机核心逻辑已通过测试验证。

## 核心代码文件

*   `HierarchicalStateMachineConfig.java`: 状态机配置，修复了分层状态的初始状态设置。
*   `StateMachineService.java`: 状态机服务，修复了状态恢复和事件发送的同步逻辑。
*   `StateMachineTest.java`: 完整的测试用例，验证了 AI 自动化流程和全局事件转换。
