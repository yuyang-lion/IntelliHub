package com.corp.mcp.service;

public final class BpmnTemplates {
    private BpmnTemplates() {}

    public static final String STANDARD_XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
              xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
              xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
              xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
              xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
              xmlns:mcp="http://corp.internal/schema/mcp-bpmn"
              id="Defs_GlobalPublish" targetNamespace="http://corp.internal/mcp">
              <bpmn:process id="wf_mcp_global_publish" name="平台标准 MCP 发布审批流" isExecutable="true">
                <bpmn:startEvent id="Start_1" name="MCP 创建提交"><bpmn:outgoing>Flow_1</bpmn:outgoing></bpmn:startEvent>
                <bpmn:userTask id="Task_OrgReview" name="机构管理员初审"
                  mcp:assigneeType="ROLE" mcp:assigneeValue="ORG_ADMIN" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="24"
                  mcp:imNotifyChannels="SLACK,FEISHU" mcp:imCardLocale="AUTO">
                  <bpmn:incoming>Flow_1</bpmn:incoming><bpmn:outgoing>Flow_2</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:exclusiveGateway id="Gw_Mode" name="Remote / Local?" default="Flow_Local">
                  <bpmn:incoming>Flow_2</bpmn:incoming><bpmn:outgoing>Flow_Remote</bpmn:outgoing><bpmn:outgoing>Flow_Local</bpmn:outgoing>
                </bpmn:exclusiveGateway>
                <bpmn:serviceTask id="Task_Probe" name="4步网关连通探测" mcp:serviceAction="GATEWAY_PROBE">
                  <bpmn:incoming>Flow_Remote</bpmn:incoming><bpmn:outgoing>Flow_3</bpmn:outgoing>
                </bpmn:serviceTask>
                <bpmn:serviceTask id="Task_Scan" name="制品安全扫描核验" mcp:serviceAction="SECURITY_SCAN">
                  <bpmn:incoming>Flow_Local</bpmn:incoming><bpmn:outgoing>Flow_4</bpmn:outgoing>
                </bpmn:serviceTask>
                <bpmn:userTask id="Task_TechReview" name="技术安全复核"
                  mcp:assigneeType="ROLE" mcp:assigneeValue="TECH_REVIEWER" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="24"
                  mcp:imNotifyChannels="SLACK,MS_TEAMS,FEISHU,WECOM" mcp:imCardLocale="AUTO">
                  <bpmn:incoming>Flow_3</bpmn:incoming><bpmn:incoming>Flow_4</bpmn:incoming><bpmn:outgoing>Flow_5</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:serviceTask id="Task_Sync" name="自动同步网关上架" mcp:serviceAction="SYNC_GATEWAY">
                  <bpmn:incoming>Flow_5</bpmn:incoming><bpmn:outgoing>Flow_6</bpmn:outgoing>
                </bpmn:serviceTask>
                <bpmn:endEvent id="End_1" name="发布上架完成"><bpmn:incoming>Flow_6</bpmn:incoming></bpmn:endEvent>
                <bpmn:sequenceFlow id="Flow_1" sourceRef="Start_1" targetRef="Task_OrgReview" />
                <bpmn:sequenceFlow id="Flow_2" sourceRef="Task_OrgReview" targetRef="Gw_Mode" />
                <bpmn:sequenceFlow id="Flow_Remote" name="Remote 模式" sourceRef="Gw_Mode" targetRef="Task_Probe">
                  <bpmn:conditionExpression xsi:type="bpmn:tFormalExpression">${mcp.invokeMode == 'REMOTE'}</bpmn:conditionExpression>
                </bpmn:sequenceFlow>
                <bpmn:sequenceFlow id="Flow_Local" name="Local 模式" sourceRef="Gw_Mode" targetRef="Task_Scan" />
                <bpmn:sequenceFlow id="Flow_3" sourceRef="Task_Probe" targetRef="Task_TechReview" />
                <bpmn:sequenceFlow id="Flow_4" sourceRef="Task_Scan" targetRef="Task_TechReview" />
                <bpmn:sequenceFlow id="Flow_5" sourceRef="Task_TechReview" targetRef="Task_Sync" />
                <bpmn:sequenceFlow id="Flow_6" sourceRef="Task_Sync" targetRef="End_1" />
              </bpmn:process>
              <bpmndi:BPMNDiagram id="BPMNDiagram_1">
                <bpmndi:BPMNPlane id="BPMNPlane_1" bpmnElement="wf_mcp_global_publish">
                  <bpmndi:BPMNShape id="Start_1_di" bpmnElement="Start_1"><dc:Bounds x="80" y="212" width="36" height="36" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Task_OrgReview_di" bpmnElement="Task_OrgReview"><dc:Bounds x="160" y="190" width="120" height="80" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Gw_Mode_di" bpmnElement="Gw_Mode" isMarkerVisible="true"><dc:Bounds x="325" y="205" width="50" height="50" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Task_Probe_di" bpmnElement="Task_Probe"><dc:Bounds x="430" y="110" width="130" height="80" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Task_Scan_di" bpmnElement="Task_Scan"><dc:Bounds x="430" y="270" width="130" height="80" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Task_TechReview_di" bpmnElement="Task_TechReview"><dc:Bounds x="620" y="190" width="120" height="80" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Task_Sync_di" bpmnElement="Task_Sync"><dc:Bounds x="790" y="190" width="130" height="80" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="End_1_di" bpmnElement="End_1"><dc:Bounds x="970" y="212" width="36" height="36" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNEdge id="Flow_1_di" bpmnElement="Flow_1"><di:waypoint x="116" y="230" /><di:waypoint x="160" y="230" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="Flow_2_di" bpmnElement="Flow_2"><di:waypoint x="280" y="230" /><di:waypoint x="325" y="230" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="Flow_Remote_di" bpmnElement="Flow_Remote"><di:waypoint x="350" y="205" /><di:waypoint x="350" y="150" /><di:waypoint x="430" y="150" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="Flow_Local_di" bpmnElement="Flow_Local"><di:waypoint x="350" y="255" /><di:waypoint x="350" y="310" /><di:waypoint x="430" y="310" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="Flow_3_di" bpmnElement="Flow_3"><di:waypoint x="560" y="150" /><di:waypoint x="590" y="150" /><di:waypoint x="590" y="230" /><di:waypoint x="620" y="230" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="Flow_4_di" bpmnElement="Flow_4"><di:waypoint x="560" y="310" /><di:waypoint x="590" y="310" /><di:waypoint x="590" y="230" /><di:waypoint x="620" y="230" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="Flow_5_di" bpmnElement="Flow_5"><di:waypoint x="740" y="230" /><di:waypoint x="790" y="230" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="Flow_6_di" bpmnElement="Flow_6"><di:waypoint x="920" y="230" /><di:waypoint x="970" y="230" /></bpmndi:BPMNEdge>
                </bpmndi:BPMNPlane>
              </bpmndi:BPMNDiagram>
            </bpmn:definitions>
            """;

    public static final String HIGHRISK_XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
              xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
              xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
              xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
              xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
              xmlns:mcp="http://corp.internal/schema/mcp-bpmn"
              id="Defs_HighRiskDual" targetNamespace="http://corp.internal/mcp">
              <bpmn:process id="wf_00601_highrisk_dual" name="信息技术中心高危双人会签流" isExecutable="true">
                <bpmn:startEvent id="Start_HR" name="MCP 提交"><bpmn:outgoing>F_1</bpmn:outgoing></bpmn:startEvent>
                <bpmn:userTask id="Activity_OrgAdmin" name="机构管理员初审"
                  mcp:assigneeType="ROLE" mcp:assigneeValue="ORG_ADMIN" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="24">
                  <bpmn:incoming>F_1</bpmn:incoming><bpmn:outgoing>F_2</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:exclusiveGateway id="Gw_HighRisk" name="含高危工具?" default="F_Normal">
                  <bpmn:incoming>F_2</bpmn:incoming><bpmn:outgoing>F_HighRisk</bpmn:outgoing><bpmn:outgoing>F_Normal</bpmn:outgoing>
                </bpmn:exclusiveGateway>
                <bpmn:parallelGateway id="Gw_ParFork" name="并行会签">
                  <bpmn:incoming>F_HighRisk</bpmn:incoming><bpmn:outgoing>F_P1</bpmn:outgoing><bpmn:outgoing>F_P2</bpmn:outgoing>
                </bpmn:parallelGateway>
                <bpmn:userTask id="Activity_TechReview" name="技术安全复核"
                  mcp:assigneeType="ROLE" mcp:assigneeValue="TECH_REVIEWER,PLATFORM_ADMIN" mcp:approvalMode="ALL" mcp:enforceSoD="true" mcp:slaHours="24">
                  <bpmn:incoming>F_P1</bpmn:incoming><bpmn:outgoing>F_J1</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:serviceTask id="Activity_ProbeHR" name="4步网关连通探测" mcp:serviceAction="GATEWAY_PROBE">
                  <bpmn:incoming>F_P2</bpmn:incoming><bpmn:outgoing>F_J2</bpmn:outgoing>
                </bpmn:serviceTask>
                <bpmn:parallelGateway id="Gw_ParJoin" name="汇聚">
                  <bpmn:incoming>F_J1</bpmn:incoming><bpmn:incoming>F_J2</bpmn:incoming><bpmn:outgoing>F_ToSync1</bpmn:outgoing>
                </bpmn:parallelGateway>
                <bpmn:serviceTask id="Activity_ProbeNorm" name="4步网关连通探测" mcp:serviceAction="GATEWAY_PROBE">
                  <bpmn:incoming>F_Normal</bpmn:incoming><bpmn:outgoing>F_ToSync2</bpmn:outgoing>
                </bpmn:serviceTask>
                <bpmn:serviceTask id="Activity_SyncGw" name="自动同步网关上架" mcp:serviceAction="SYNC_GATEWAY">
                  <bpmn:incoming>F_ToSync1</bpmn:incoming><bpmn:incoming>F_ToSync2</bpmn:incoming><bpmn:outgoing>F_End</bpmn:outgoing>
                </bpmn:serviceTask>
                <bpmn:endEvent id="End_HR" name="已发布"><bpmn:incoming>F_End</bpmn:incoming></bpmn:endEvent>
                <bpmn:sequenceFlow id="F_1" sourceRef="Start_HR" targetRef="Activity_OrgAdmin" />
                <bpmn:sequenceFlow id="F_2" sourceRef="Activity_OrgAdmin" targetRef="Gw_HighRisk" />
                <bpmn:sequenceFlow id="F_HighRisk" name="高危 HITL == true" sourceRef="Gw_HighRisk" targetRef="Gw_ParFork">
                  <bpmn:conditionExpression xsi:type="bpmn:tFormalExpression">${mcp.hasHighRiskTool == true}</bpmn:conditionExpression>
                </bpmn:sequenceFlow>
                <bpmn:sequenceFlow id="F_Normal" name="默认流向 · 普通工具" sourceRef="Gw_HighRisk" targetRef="Activity_ProbeNorm" />
                <bpmn:sequenceFlow id="F_P1" sourceRef="Gw_ParFork" targetRef="Activity_TechReview" />
                <bpmn:sequenceFlow id="F_P2" sourceRef="Gw_ParFork" targetRef="Activity_ProbeHR" />
                <bpmn:sequenceFlow id="F_J1" sourceRef="Activity_TechReview" targetRef="Gw_ParJoin" />
                <bpmn:sequenceFlow id="F_J2" sourceRef="Activity_ProbeHR" targetRef="Gw_ParJoin" />
                <bpmn:sequenceFlow id="F_ToSync1" sourceRef="Gw_ParJoin" targetRef="Activity_SyncGw" />
                <bpmn:sequenceFlow id="F_ToSync2" sourceRef="Activity_ProbeNorm" targetRef="Activity_SyncGw" />
                <bpmn:sequenceFlow id="F_End" sourceRef="Activity_SyncGw" targetRef="End_HR" />
              </bpmn:process>
              <bpmndi:BPMNDiagram id="BPMNDiagram_HR">
                <bpmndi:BPMNPlane id="BPMNPlane_HR" bpmnElement="wf_00601_highrisk_dual">
                  <bpmndi:BPMNShape id="Start_HR_di" bpmnElement="Start_HR"><dc:Bounds x="60" y="252" width="36" height="36" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Activity_OrgAdmin_di" bpmnElement="Activity_OrgAdmin"><dc:Bounds x="135" y="230" width="130" height="80" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Gw_HighRisk_di" bpmnElement="Gw_HighRisk" isMarkerVisible="true"><dc:Bounds x="310" y="245" width="50" height="50" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Gw_ParFork_di" bpmnElement="Gw_ParFork"><dc:Bounds x="415" y="145" width="50" height="50" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Activity_TechReview_di" bpmnElement="Activity_TechReview"><dc:Bounds x="515" y="65" width="140" height="80" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Activity_ProbeHR_di" bpmnElement="Activity_ProbeHR"><dc:Bounds x="515" y="195" width="140" height="80" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Gw_ParJoin_di" bpmnElement="Gw_ParJoin"><dc:Bounds x="705" y="145" width="50" height="50" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Activity_ProbeNorm_di" bpmnElement="Activity_ProbeNorm"><dc:Bounds x="515" y="345" width="140" height="80" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Activity_SyncGw_di" bpmnElement="Activity_SyncGw"><dc:Bounds x="795" y="230" width="135" height="80" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="End_HR_di" bpmnElement="End_HR"><dc:Bounds x="975" y="252" width="36" height="36" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNEdge id="F_1_di" bpmnElement="F_1"><di:waypoint x="96" y="270" /><di:waypoint x="135" y="270" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="F_2_di" bpmnElement="F_2"><di:waypoint x="265" y="270" /><di:waypoint x="310" y="270" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="F_HighRisk_di" bpmnElement="F_HighRisk"><di:waypoint x="335" y="245" /><di:waypoint x="335" y="170" /><di:waypoint x="415" y="170" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="F_Normal_di" bpmnElement="F_Normal"><di:waypoint x="335" y="295" /><di:waypoint x="335" y="385" /><di:waypoint x="515" y="385" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="F_P1_di" bpmnElement="F_P1"><di:waypoint x="440" y="145" /><di:waypoint x="440" y="105" /><di:waypoint x="515" y="105" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="F_P2_di" bpmnElement="F_P2"><di:waypoint x="440" y="195" /><di:waypoint x="440" y="235" /><di:waypoint x="515" y="235" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="F_J1_di" bpmnElement="F_J1"><di:waypoint x="655" y="105" /><di:waypoint x="730" y="105" /><di:waypoint x="730" y="145" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="F_J2_di" bpmnElement="F_J2"><di:waypoint x="655" y="235" /><di:waypoint x="730" y="235" /><di:waypoint x="730" y="195" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="F_ToSync1_di" bpmnElement="F_ToSync1"><di:waypoint x="755" y="170" /><di:waypoint x="862" y="170" /><di:waypoint x="862" y="230" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="F_ToSync2_di" bpmnElement="F_ToSync2"><di:waypoint x="655" y="385" /><di:waypoint x="862" y="385" /><di:waypoint x="862" y="310" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="F_End_di" bpmnElement="F_End"><di:waypoint x="930" y="270" /><di:waypoint x="975" y="270" /></bpmndi:BPMNEdge>
                </bpmndi:BPMNPlane>
              </bpmndi:BPMNDiagram>
            </bpmn:definitions>
            """;

    public static final String LITE_XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
              xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
              xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
              xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
              xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
              xmlns:mcp="http://corp.internal/schema/mcp-bpmn"
              id="Defs_UserLite" targetNamespace="http://corp.internal/mcp">
              <bpmn:process id="wf_user_zhangwei_lite" name="轻量快速单签审批流" isExecutable="true">
                <bpmn:startEvent id="Start_L" name="提交创建"><bpmn:outgoing>L_1</bpmn:outgoing></bpmn:startEvent>
                <bpmn:userTask id="Task_LApprove" name="指定审批人单签"
                  mcp:assigneeType="USER" mcp:assigneeValue="u_lina" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="12">
                  <bpmn:incoming>L_1</bpmn:incoming><bpmn:outgoing>L_2</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:serviceTask id="Task_LProbe" name="4步网关连通探测" mcp:serviceAction="GATEWAY_PROBE">
                  <bpmn:incoming>L_2</bpmn:incoming><bpmn:outgoing>L_3</bpmn:outgoing>
                </bpmn:serviceTask>
                <bpmn:serviceTask id="Task_LSync" name="自动同步网关" mcp:serviceAction="SYNC_GATEWAY">
                  <bpmn:incoming>L_3</bpmn:incoming><bpmn:outgoing>L_4</bpmn:outgoing>
                </bpmn:serviceTask>
                <bpmn:endEvent id="End_L" name="完成发布"><bpmn:incoming>L_4</bpmn:incoming></bpmn:endEvent>
                <bpmn:sequenceFlow id="L_1" sourceRef="Start_L" targetRef="Task_LApprove" />
                <bpmn:sequenceFlow id="L_2" sourceRef="Task_LApprove" targetRef="Task_LProbe" />
                <bpmn:sequenceFlow id="L_3" sourceRef="Task_LProbe" targetRef="Task_LSync" />
                <bpmn:sequenceFlow id="L_4" sourceRef="Task_LSync" targetRef="End_L" />
              </bpmn:process>
              <bpmndi:BPMNDiagram id="BPMNDiagram_L">
                <bpmndi:BPMNPlane id="BPMNPlane_L" bpmnElement="wf_user_zhangwei_lite">
                  <bpmndi:BPMNShape id="Start_L_di" bpmnElement="Start_L"><dc:Bounds x="90" y="182" width="36" height="36" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Task_LApprove_di" bpmnElement="Task_LApprove"><dc:Bounds x="180" y="160" width="130" height="80" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Task_LProbe_di" bpmnElement="Task_LProbe"><dc:Bounds x="370" y="160" width="135" height="80" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="Task_LSync_di" bpmnElement="Task_LSync"><dc:Bounds x="565" y="160" width="130" height="80" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="End_L_di" bpmnElement="End_L"><dc:Bounds x="755" y="182" width="36" height="36" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNEdge id="L_1_di" bpmnElement="L_1"><di:waypoint x="126" y="200" /><di:waypoint x="180" y="200" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="L_2_di" bpmnElement="L_2"><di:waypoint x="310" y="200" /><di:waypoint x="370" y="200" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="L_3_di" bpmnElement="L_3"><di:waypoint x="505" y="200" /><di:waypoint x="565" y="200" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="L_4_di" bpmnElement="L_4"><di:waypoint x="695" y="200" /><di:waypoint x="755" y="200" /></bpmndi:BPMNEdge>
                </bpmndi:BPMNPlane>
              </bpmndi:BPMNDiagram>
            </bpmn:definitions>
            """;

    public static final String NET_POLICY_XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                              xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                              xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
                              xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
                              xmlns:mcp="http://corp.internal/schema/mcp-bpmn"
                              id="Defs_NetPolicy_Std" targetNamespace="http://corp.internal/bpmn">
              <bpmn:process id="wf_net_policy_global" name="平台标准网络开通与外联放行审批流" isExecutable="true">
                <bpmn:startEvent id="StartEvent_1" name="提交网络开通申请">
                  <bpmn:outgoing>Flow_NP_1</bpmn:outgoing>
                </bpmn:startEvent>
                <bpmn:userTask id="Task_OpsNetReview" name="运维网络核验"
                  mcp:assigneeType="ROLE" mcp:assigneeValue="OPS_VERIFIER,PLATFORM_ADMIN" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="24">
                  <bpmn:incoming>Flow_NP_1</bpmn:incoming>
                  <bpmn:outgoing>Flow_NP_2</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:userTask id="Task_SecNetReview" name="技术安全复核"
                  mcp:assigneeType="ROLE" mcp:assigneeValue="TECH_REVIEWER,PLATFORM_ADMIN" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="24">
                  <bpmn:incoming>Flow_NP_2</bpmn:incoming>
                  <bpmn:outgoing>Flow_NP_3</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:endEvent id="EndEvent_1" name="审批通过并加入允许名单">
                  <bpmn:incoming>Flow_NP_3</bpmn:incoming>
                </bpmn:endEvent>
                <bpmn:sequenceFlow id="Flow_NP_1" sourceRef="StartEvent_1" targetRef="Task_OpsNetReview"/>
                <bpmn:sequenceFlow id="Flow_NP_2" sourceRef="Task_OpsNetReview" targetRef="Task_SecNetReview"/>
                <bpmn:sequenceFlow id="Flow_NP_3" sourceRef="Task_SecNetReview" targetRef="EndEvent_1"/>
              </bpmn:process>
              <bpmndi:BPMNDiagram id="Diag_NP_1">
                <bpmndi:BPMNPlane id="Plane_NP_1" bpmnElement="wf_net_policy_global">
                  <bpmndi:BPMNShape id="S_NP_Start" bpmnElement="StartEvent_1"><dc:Bounds x="80" y="162" width="36" height="36"/></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="S_NP_Ops" bpmnElement="Task_OpsNetReview"><dc:Bounds x="180" y="140" width="140" height="80"/></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="S_NP_Sec" bpmnElement="Task_SecNetReview"><dc:Bounds x="390" y="140" width="140" height="80"/></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="S_NP_End" bpmnElement="EndEvent_1"><dc:Bounds x="600" y="162" width="36" height="36"/></bpmndi:BPMNShape>
                  <bpmndi:BPMNEdge id="E_NP_1" bpmnElement="Flow_NP_1"><di:waypoint x="116" y="180"/><di:waypoint x="180" y="180"/></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="E_NP_2" bpmnElement="Flow_NP_2"><di:waypoint x="320" y="180"/><di:waypoint x="390" y="180"/></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="E_NP_3" bpmnElement="Flow_NP_3"><di:waypoint x="530" y="180"/><di:waypoint x="600" y="180"/></bpmndi:BPMNEdge>
                </bpmndi:BPMNPlane>
              </bpmndi:BPMNDiagram>
            </bpmn:definitions>
            """;

    public static final String CLI_PUBLISH_XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                              xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                              xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
                              xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
                              xmlns:mcp="http://corp.internal/schema/mcp-bpmn"
                              id="Defs_CliPublish_Std" targetNamespace="http://corp.internal/bpmn">
              <bpmn:process id="wf_cli_publish_global" name="平台标准 CLI 发布与版本升级审批流" isExecutable="true">
                <bpmn:startEvent id="StartEvent_CLI" name="提交 CLI 发布或版本升级">
                  <bpmn:outgoing>Flow_CLI_1</bpmn:outgoing>
                </bpmn:startEvent>
                <bpmn:userTask id="Task_CliSecReview" name="供应链与护栏安全初审"
                  mcp:assigneeType="ROLE" mcp:assigneeValue="TECH_REVIEWER,PLATFORM_ADMIN" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="24"
                  mcp:imNotifyChannels="SLACK,FEISHU,WECOM" mcp:imCardLocale="AUTO">
                  <bpmn:incoming>Flow_CLI_1</bpmn:incoming>
                  <bpmn:outgoing>Flow_CLI_2</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:userTask id="Task_CliOpsReview" name="平台运维与机构复核"
                  mcp:assigneeType="ROLE" mcp:assigneeValue="OPS_VERIFIER,ORG_ADMIN,PLATFORM_ADMIN" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="24">
                  <bpmn:incoming>Flow_CLI_2</bpmn:incoming>
                  <bpmn:outgoing>Flow_CLI_3</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:endEvent id="EndEvent_CLI" name="审批通过并原子上架/开放更新服务">
                  <bpmn:incoming>Flow_CLI_3</bpmn:incoming>
                </bpmn:endEvent>
                <bpmn:sequenceFlow id="Flow_CLI_1" sourceRef="StartEvent_CLI" targetRef="Task_CliSecReview"/>
                <bpmn:sequenceFlow id="Flow_CLI_2" sourceRef="Task_CliSecReview" targetRef="Task_CliOpsReview"/>
                <bpmn:sequenceFlow id="Flow_CLI_3" sourceRef="Task_CliOpsReview" targetRef="EndEvent_CLI"/>
              </bpmn:process>
              <bpmndi:BPMNDiagram id="Diag_CLI_1">
                <bpmndi:BPMNPlane id="Plane_CLI_1" bpmnElement="wf_cli_publish_global">
                  <bpmndi:BPMNShape id="S_CLI_Start" bpmnElement="StartEvent_CLI"><dc:Bounds x="80" y="162" width="36" height="36"/></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="S_CLI_Sec" bpmnElement="Task_CliSecReview"><dc:Bounds x="180" y="140" width="150" height="80"/></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="S_CLI_Ops" bpmnElement="Task_CliOpsReview"><dc:Bounds x="400" y="140" width="150" height="80"/></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="S_CLI_End" bpmnElement="EndEvent_CLI"><dc:Bounds x="620" y="162" width="36" height="36"/></bpmndi:BPMNShape>
                  <bpmndi:BPMNEdge id="E_CLI_1" bpmnElement="Flow_CLI_1"><di:waypoint x="116" y="180"/><di:waypoint x="180" y="180"/></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="E_CLI_2" bpmnElement="Flow_CLI_2"><di:waypoint x="330" y="180"/><di:waypoint x="400" y="180"/></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="E_CLI_3" bpmnElement="Flow_CLI_3"><di:waypoint x="550" y="180"/><di:waypoint x="620" y="180"/></bpmndi:BPMNEdge>
                </bpmndi:BPMNPlane>
              </bpmndi:BPMNDiagram>
            </bpmn:definitions>
            """;

    public static final String BUNDLE_PUBLISH_XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                              xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                              xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
                              xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
                              xmlns:mcp="http://corp.internal/schema/mcp-bpmn"
                              id="Defs_BundlePublish_Std" targetNamespace="http://corp.internal/bpmn">
              <bpmn:process id="wf_bundle_publish_global" name="平台标准岗位能力包（vMCP）发布审批流" isExecutable="true">
                <bpmn:startEvent id="StartEvent_BDL" name="提交岗位能力包发布">
                  <bpmn:outgoing>Flow_BDL_1</bpmn:outgoing>
                </bpmn:startEvent>
                <bpmn:userTask id="Task_BdlSecReview" name="工具裁剪与越权风险审核"
                  mcp:assigneeType="ROLE" mcp:assigneeValue="TECH_REVIEWER,PLATFORM_ADMIN" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="24">
                  <bpmn:incoming>Flow_BDL_1</bpmn:incoming>
                  <bpmn:outgoing>Flow_BDL_2</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:endEvent id="EndEvent_BDL" name="审批通过并全员热更新生效">
                  <bpmn:incoming>Flow_BDL_2</bpmn:incoming>
                </bpmn:endEvent>
                <bpmn:sequenceFlow id="Flow_BDL_1" sourceRef="StartEvent_BDL" targetRef="Task_BdlSecReview"/>
                <bpmn:sequenceFlow id="Flow_BDL_2" sourceRef="Task_BdlSecReview" targetRef="EndEvent_BDL"/>
              </bpmn:process>
              <bpmndi:BPMNDiagram id="Diag_BDL_1">
                <bpmndi:BPMNPlane id="Plane_BDL_1" bpmnElement="wf_bundle_publish_global">
                  <bpmndi:BPMNShape id="S_BDL_Start" bpmnElement="StartEvent_BDL"><dc:Bounds x="80" y="162" width="36" height="36"/></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="S_BDL_Sec" bpmnElement="Task_BdlSecReview"><dc:Bounds x="190" y="140" width="160" height="80"/></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="S_BDL_End" bpmnElement="EndEvent_BDL"><dc:Bounds x="430" y="162" width="36" height="36"/></bpmndi:BPMNShape>
                  <bpmndi:BPMNEdge id="E_BDL_1" bpmnElement="Flow_BDL_1"><di:waypoint x="116" y="180"/><di:waypoint x="190" y="180"/></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="E_BDL_2" bpmnElement="Flow_BDL_2"><di:waypoint x="350" y="180"/><di:waypoint x="430" y="180"/></bpmndi:BPMNEdge>
                </bpmndi:BPMNPlane>
              </bpmndi:BPMNDiagram>
            </bpmn:definitions>
            """;

    public static final String CLI_HITL_XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                              xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                              xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
                              xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
                              xmlns:mcp="http://corp.internal/schema/mcp-bpmn"
                              id="Defs_CliHitl_Fast" targetNamespace="http://corp.internal/bpmn">
              <bpmn:process id="wf_cli_hitl_fast" name="CLI 高危子命令人工确认 (HITL) 审批流" isExecutable="true">
                <bpmn:startEvent id="StartEvent_HITL" name="本地 ih 触发高危子命令挂起">
                  <bpmn:outgoing>Flow_HITL_1</bpmn:outgoing>
                </bpmn:startEvent>
                <bpmn:userTask id="Task_HitlConfirm" name="安全审核员人工二次确认 (HITL)"
                  mcp:assigneeType="ROLE" mcp:assigneeValue="TECH_REVIEWER,OPS_VERIFIER,PLATFORM_ADMIN" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="1"
                  mcp:imNotifyChannels="SLACK,MS_TEAMS,FEISHU,WECOM" mcp:imUrgent="true" mcp:imCardLocale="AUTO">
                  <bpmn:incoming>Flow_HITL_1</bpmn:incoming>
                  <bpmn:outgoing>Flow_HITL_2</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:endEvent id="EndEvent_HITL" name="放行并签发 60s 零落盘执行票据">
                  <bpmn:incoming>Flow_HITL_2</bpmn:incoming>
                </bpmn:endEvent>
                <bpmn:sequenceFlow id="Flow_HITL_1" sourceRef="StartEvent_HITL" targetRef="Task_HitlConfirm"/>
                <bpmn:sequenceFlow id="Flow_HITL_2" sourceRef="Task_HitlConfirm" targetRef="EndEvent_HITL"/>
              </bpmn:process>
              <bpmndi:BPMNDiagram id="Diag_HITL_1">
                <bpmndi:BPMNPlane id="Plane_HITL_1" bpmnElement="wf_cli_hitl_fast">
                  <bpmndi:BPMNShape id="S_HITL_Start" bpmnElement="StartEvent_HITL"><dc:Bounds x="80" y="162" width="36" height="36"/></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="S_HITL_Confirm" bpmnElement="Task_HitlConfirm"><dc:Bounds x="190" y="140" width="180" height="80"/></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="S_HITL_End" bpmnElement="EndEvent_HITL"><dc:Bounds x="450" y="162" width="36" height="36"/></bpmndi:BPMNShape>
                  <bpmndi:BPMNEdge id="E_HITL_1" bpmnElement="Flow_HITL_1"><di:waypoint x="116" y="180"/><di:waypoint x="190" y="180"/></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="E_HITL_2" bpmnElement="Flow_HITL_2"><di:waypoint x="370" y="180"/><di:waypoint x="450" y="180"/></bpmndi:BPMNEdge>
                </bpmndi:BPMNPlane>
              </bpmndi:BPMNDiagram>
            </bpmn:definitions>
            """;

    public static String byTemplate(String tpl) {
        if ("HIGHRISK".equalsIgnoreCase(tpl)) return HIGHRISK_XML;
        if ("LITE".equalsIgnoreCase(tpl)) return LITE_XML;
        if ("NET_POLICY".equalsIgnoreCase(tpl)) return NET_POLICY_XML;
        if ("CLI_PUBLISH".equalsIgnoreCase(tpl)) return CLI_PUBLISH_XML;
        if ("BUNDLE_PUBLISH".equalsIgnoreCase(tpl)) return BUNDLE_PUBLISH_XML;
        if ("CLI_HITL".equalsIgnoreCase(tpl)) return CLI_HITL_XML;
        return STANDARD_XML;
    }
}
