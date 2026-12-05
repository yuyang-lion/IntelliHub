// 预置 5 套标准 OMG BPMN 2.0 XML 流程模板（带完整 bpmndi 坐标与 mcp:* 业务扩展属性）

export const BPMN_XML_GLOBAL_PUBLISH = `<?xml version="1.0" encoding="UTF-8"?>
<bpmn:definitions xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
  xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
  xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
  xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
  xmlns:mcp="http://corp.internal/schema/mcp-bpmn"
  id="Defs_GlobalPublish" targetNamespace="http://corp.internal/mcp">
  <bpmn:process id="wf_mcp_global_publish" name="平台标准 MCP 发布审批流" isExecutable="true">
    <bpmn:startEvent id="Start_1" name="MCP 创建提交">
      <bpmn:outgoing>Flow_1</bpmn:outgoing>
    </bpmn:startEvent>
    <bpmn:userTask id="Task_OrgReview" name="机构管理员初审"
      mcp:assigneeType="ROLE" mcp:assigneeValue="ORG_ADMIN" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="24">
      <bpmn:incoming>Flow_1</bpmn:incoming>
      <bpmn:outgoing>Flow_2</bpmn:outgoing>
    </bpmn:userTask>
    <bpmn:exclusiveGateway id="Gw_Mode" name="Remote / Local?" default="Flow_Local">
      <bpmn:incoming>Flow_2</bpmn:incoming>
      <bpmn:outgoing>Flow_Remote</bpmn:outgoing>
      <bpmn:outgoing>Flow_Local</bpmn:outgoing>
    </bpmn:exclusiveGateway>
    <bpmn:serviceTask id="Task_Probe" name="4步网关连通探测" mcp:serviceAction="GATEWAY_PROBE">
      <bpmn:incoming>Flow_Remote</bpmn:incoming>
      <bpmn:outgoing>Flow_3</bpmn:outgoing>
    </bpmn:serviceTask>
    <bpmn:serviceTask id="Task_Scan" name="制品安全扫描核验" mcp:serviceAction="SECURITY_SCAN">
      <bpmn:incoming>Flow_Local</bpmn:incoming>
      <bpmn:outgoing>Flow_4</bpmn:outgoing>
    </bpmn:serviceTask>
    <bpmn:userTask id="Task_TechReview" name="技术安全复核"
      mcp:assigneeType="ROLE" mcp:assigneeValue="TECH_REVIEWER" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="24">
      <bpmn:incoming>Flow_3</bpmn:incoming>
      <bpmn:incoming>Flow_4</bpmn:incoming>
      <bpmn:outgoing>Flow_5</bpmn:outgoing>
    </bpmn:userTask>
    <bpmn:serviceTask id="Task_Sync" name="自动同步网关上架" mcp:serviceAction="SYNC_GATEWAY">
      <bpmn:incoming>Flow_5</bpmn:incoming>
      <bpmn:outgoing>Flow_6</bpmn:outgoing>
    </bpmn:serviceTask>
    <bpmn:endEvent id="End_1" name="发布上架完成">
      <bpmn:incoming>Flow_6</bpmn:incoming>
    </bpmn:endEvent>
    <bpmn:sequenceFlow id="Flow_1" sourceRef="Start_1" targetRef="Task_OrgReview" />
    <bpmn:sequenceFlow id="Flow_2" sourceRef="Task_OrgReview" targetRef="Gw_Mode" />
    <bpmn:sequenceFlow id="Flow_Remote" name="Remote 模式" sourceRef="Gw_Mode" targetRef="Task_Probe">
      <bpmn:conditionExpression xsi:type="bpmn:tFormalExpression">\${mcp.invokeMode == 'REMOTE'}</bpmn:conditionExpression>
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
</bpmn:definitions>`;

export const BPMN_XML_HIGHRISK_DUAL = `<?xml version="1.0" encoding="UTF-8"?>
<bpmn:definitions xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
  xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
  xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
  xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
  xmlns:mcp="http://corp.internal/schema/mcp-bpmn"
  id="Defs_HighRiskDual" targetNamespace="http://corp.internal/mcp">
  <bpmn:process id="wf_00601_highrisk_dual" name="信息技术中心高危双人会签流" isExecutable="true">
    <bpmn:startEvent id="Start_HR" name="MCP 提交">
      <bpmn:outgoing>F_1</bpmn:outgoing>
    </bpmn:startEvent>
    <bpmn:userTask id="Activity_OrgAdmin" name="机构管理员初审"
      mcp:assigneeType="ROLE" mcp:assigneeValue="ORG_ADMIN" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="24">
      <bpmn:incoming>F_1</bpmn:incoming>
      <bpmn:outgoing>F_2</bpmn:outgoing>
    </bpmn:userTask>
    <bpmn:exclusiveGateway id="Gw_HighRisk" name="含高危工具?" default="F_Normal">
      <bpmn:incoming>F_2</bpmn:incoming>
      <bpmn:outgoing>F_HighRisk</bpmn:outgoing>
      <bpmn:outgoing>F_Normal</bpmn:outgoing>
    </bpmn:exclusiveGateway>
    <bpmn:parallelGateway id="Gw_ParFork" name="并行会签">
      <bpmn:incoming>F_HighRisk</bpmn:incoming>
      <bpmn:outgoing>F_P1</bpmn:outgoing>
      <bpmn:outgoing>F_P2</bpmn:outgoing>
    </bpmn:parallelGateway>
    <bpmn:userTask id="Activity_TechReview" name="技术安全复核"
      mcp:assigneeType="ROLE" mcp:assigneeValue="TECH_REVIEWER,PLATFORM_ADMIN" mcp:approvalMode="ALL" mcp:enforceSoD="true" mcp:slaHours="24">
      <bpmn:incoming>F_P1</bpmn:incoming>
      <bpmn:outgoing>F_J1</bpmn:outgoing>
    </bpmn:userTask>
    <bpmn:serviceTask id="Activity_ProbeHR" name="4步网关连通探测" mcp:serviceAction="GATEWAY_PROBE">
      <bpmn:incoming>F_P2</bpmn:incoming>
      <bpmn:outgoing>F_J2</bpmn:outgoing>
    </bpmn:serviceTask>
    <bpmn:parallelGateway id="Gw_ParJoin" name="汇聚">
      <bpmn:incoming>F_J1</bpmn:incoming>
      <bpmn:incoming>F_J2</bpmn:incoming>
      <bpmn:outgoing>F_ToSync1</bpmn:outgoing>
    </bpmn:parallelGateway>
    <bpmn:serviceTask id="Activity_ProbeNorm" name="4步网关连通探测" mcp:serviceAction="GATEWAY_PROBE">
      <bpmn:incoming>F_Normal</bpmn:incoming>
      <bpmn:outgoing>F_ToSync2</bpmn:outgoing>
    </bpmn:serviceTask>
    <bpmn:serviceTask id="Activity_SyncGw" name="自动同步网关上架" mcp:serviceAction="SYNC_GATEWAY">
      <bpmn:incoming>F_ToSync1</bpmn:incoming>
      <bpmn:incoming>F_ToSync2</bpmn:incoming>
      <bpmn:outgoing>F_End</bpmn:outgoing>
    </bpmn:serviceTask>
    <bpmn:endEvent id="End_HR" name="已发布">
      <bpmn:incoming>F_End</bpmn:incoming>
    </bpmn:endEvent>
    <bpmn:sequenceFlow id="F_1" sourceRef="Start_HR" targetRef="Activity_OrgAdmin" />
    <bpmn:sequenceFlow id="F_2" sourceRef="Activity_OrgAdmin" targetRef="Gw_HighRisk" />
    <bpmn:sequenceFlow id="F_HighRisk" name="高危 HITL == true" sourceRef="Gw_HighRisk" targetRef="Gw_ParFork">
      <bpmn:conditionExpression xsi:type="bpmn:tFormalExpression">\${mcp.hasHighRiskTool == true}</bpmn:conditionExpression>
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
</bpmn:definitions>`;

export const BPMN_XML_ZJ_REMOTE_FAST = `<?xml version="1.0" encoding="UTF-8"?>
<bpmn:definitions xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
  xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
  xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
  xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
  xmlns:mcp="http://corp.internal/schema/mcp-bpmn"
  id="Defs_ZJFast" targetNamespace="http://corp.internal/mcp">
  <bpmn:process id="wf_57101_remote_fast" name="浙江中台 Remote 快速发布流" isExecutable="true">
    <bpmn:startEvent id="Start_ZJ" name="MCP 提交"><bpmn:outgoing>ZJ_1</bpmn:outgoing></bpmn:startEvent>
    <bpmn:userTask id="Task_ZJOrg" name="省分机构初审"
      mcp:assigneeType="ROLE" mcp:assigneeValue="ORG_ADMIN" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="12">
      <bpmn:incoming>ZJ_1</bpmn:incoming><bpmn:outgoing>ZJ_2</bpmn:outgoing>
    </bpmn:userTask>
    <bpmn:serviceTask id="Task_ZJProbe" name="4步网关连通探测" mcp:serviceAction="GATEWAY_PROBE">
      <bpmn:incoming>ZJ_2</bpmn:incoming><bpmn:outgoing>ZJ_3</bpmn:outgoing>
    </bpmn:serviceTask>
    <bpmn:userTask id="Task_ZJTech" name="技术安全复核"
      mcp:assigneeType="ROLE" mcp:assigneeValue="TECH_REVIEWER" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="24">
      <bpmn:incoming>ZJ_3</bpmn:incoming><bpmn:outgoing>ZJ_4</bpmn:outgoing>
    </bpmn:userTask>
    <bpmn:serviceTask id="Task_ZJSync" name="自动同步上架" mcp:serviceAction="SYNC_GATEWAY">
      <bpmn:incoming>ZJ_4</bpmn:incoming><bpmn:outgoing>ZJ_5</bpmn:outgoing>
    </bpmn:serviceTask>
    <bpmn:endEvent id="End_ZJ" name="已发布"><bpmn:incoming>ZJ_5</bpmn:incoming></bpmn:endEvent>
    <bpmn:sequenceFlow id="ZJ_1" sourceRef="Start_ZJ" targetRef="Task_ZJOrg" />
    <bpmn:sequenceFlow id="ZJ_2" sourceRef="Task_ZJOrg" targetRef="Task_ZJProbe" />
    <bpmn:sequenceFlow id="ZJ_3" sourceRef="Task_ZJProbe" targetRef="Task_ZJTech" />
    <bpmn:sequenceFlow id="ZJ_4" sourceRef="Task_ZJTech" targetRef="Task_ZJSync" />
    <bpmn:sequenceFlow id="ZJ_5" sourceRef="Task_ZJSync" targetRef="End_ZJ" />
  </bpmn:process>
  <bpmndi:BPMNDiagram id="BPMNDiagram_ZJ">
    <bpmndi:BPMNPlane id="BPMNPlane_ZJ" bpmnElement="wf_57101_remote_fast">
      <bpmndi:BPMNShape id="Start_ZJ_di" bpmnElement="Start_ZJ"><dc:Bounds x="70" y="182" width="36" height="36" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="Task_ZJOrg_di" bpmnElement="Task_ZJOrg"><dc:Bounds x="155" y="160" width="125" height="80" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="Task_ZJProbe_di" bpmnElement="Task_ZJProbe"><dc:Bounds x="330" y="160" width="130" height="80" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="Task_ZJTech_di" bpmnElement="Task_ZJTech"><dc:Bounds x="510" y="160" width="125" height="80" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="Task_ZJSync_di" bpmnElement="Task_ZJSync"><dc:Bounds x="685" y="160" width="125" height="80" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="End_ZJ_di" bpmnElement="End_ZJ"><dc:Bounds x="860" y="182" width="36" height="36" /></bpmndi:BPMNShape>
      <bpmndi:BPMNEdge id="ZJ_1_di" bpmnElement="ZJ_1"><di:waypoint x="106" y="200" /><di:waypoint x="155" y="200" /></bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="ZJ_2_di" bpmnElement="ZJ_2"><di:waypoint x="280" y="200" /><di:waypoint x="330" y="200" /></bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="ZJ_3_di" bpmnElement="ZJ_3"><di:waypoint x="460" y="200" /><di:waypoint x="510" y="200" /></bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="ZJ_4_di" bpmnElement="ZJ_4"><di:waypoint x="635" y="200" /><di:waypoint x="685" y="200" /></bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="ZJ_5_di" bpmnElement="ZJ_5"><di:waypoint x="810" y="200" /><di:waypoint x="860" y="200" /></bpmndi:BPMNEdge>
    </bpmndi:BPMNPlane>
  </bpmndi:BPMNDiagram>
</bpmn:definitions>`;

export const BPMN_XML_USER_LITE = `<?xml version="1.0" encoding="UTF-8"?>
<bpmn:definitions xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
  xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
  xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
  xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
  xmlns:mcp="http://corp.internal/schema/mcp-bpmn"
  id="Defs_UserLite" targetNamespace="http://corp.internal/mcp">
  <bpmn:process id="wf_user_zhangwei_lite" name="我的测试应用轻量审批流" isExecutable="true">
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
</bpmn:definitions>`;

export const BPMN_XML_CHANGE_REVIEW = `<?xml version="1.0" encoding="UTF-8"?>
<bpmn:definitions xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
  xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
  xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
  xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
  xmlns:mcp="http://corp.internal/schema/mcp-bpmn"
  id="Defs_ChangeReview" targetNamespace="http://corp.internal/mcp">
  <bpmn:process id="wf_mcp_change_review" name="MCP 变更影响面复核流程" isExecutable="true">
    <bpmn:startEvent id="Start_C" name="提交变更"><bpmn:outgoing>C_1</bpmn:outgoing></bpmn:startEvent>
    <bpmn:serviceTask id="Task_CNotify" name="通知受影响应用" mcp:serviceAction="NOTIFY_WEBHOOK">
      <bpmn:incoming>C_1</bpmn:incoming><bpmn:outgoing>C_2</bpmn:outgoing>
    </bpmn:serviceTask>
    <bpmn:userTask id="Task_COrg" name="机构管理员审核"
      mcp:assigneeType="ROLE" mcp:assigneeValue="ORG_ADMIN" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="24">
      <bpmn:incoming>C_2</bpmn:incoming><bpmn:outgoing>C_3</bpmn:outgoing>
    </bpmn:userTask>
    <bpmn:userTask id="Task_CTech" name="技术变更复核"
      mcp:assigneeType="ROLE" mcp:assigneeValue="TECH_REVIEWER" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="24">
      <bpmn:incoming>C_3</bpmn:incoming><bpmn:outgoing>C_4</bpmn:outgoing>
    </bpmn:userTask>
    <bpmn:serviceTask id="Task_CSync" name="热更新网关路由" mcp:serviceAction="SYNC_GATEWAY">
      <bpmn:incoming>C_4</bpmn:incoming><bpmn:outgoing>C_5</bpmn:outgoing>
    </bpmn:serviceTask>
    <bpmn:endEvent id="End_C" name="变更生效"><bpmn:incoming>C_5</bpmn:incoming></bpmn:endEvent>
    <bpmn:sequenceFlow id="C_1" sourceRef="Start_C" targetRef="Task_CNotify" />
    <bpmn:sequenceFlow id="C_2" sourceRef="Task_CNotify" targetRef="Task_COrg" />
    <bpmn:sequenceFlow id="C_3" sourceRef="Task_COrg" targetRef="Task_CTech" />
    <bpmn:sequenceFlow id="C_4" sourceRef="Task_CTech" targetRef="Task_CSync" />
    <bpmn:sequenceFlow id="C_5" sourceRef="Task_CSync" targetRef="End_C" />
  </bpmn:process>
  <bpmndi:BPMNDiagram id="BPMNDiagram_C">
    <bpmndi:BPMNPlane id="BPMNPlane_C" bpmnElement="wf_mcp_change_review">
      <bpmndi:BPMNShape id="Start_C_di" bpmnElement="Start_C"><dc:Bounds x="70" y="182" width="36" height="36" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="Task_CNotify_di" bpmnElement="Task_CNotify"><dc:Bounds x="155" y="160" width="125" height="80" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="Task_COrg_di" bpmnElement="Task_COrg"><dc:Bounds x="330" y="160" width="125" height="80" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="Task_CTech_di" bpmnElement="Task_CTech"><dc:Bounds x="505" y="160" width="125" height="80" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="Task_CSync_di" bpmnElement="Task_CSync"><dc:Bounds x="680" y="160" width="125" height="80" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="End_C_di" bpmnElement="End_C"><dc:Bounds x="855" y="182" width="36" height="36" /></bpmndi:BPMNShape>
      <bpmndi:BPMNEdge id="C_1_di" bpmnElement="C_1"><di:waypoint x="106" y="200" /><di:waypoint x="155" y="200" /></bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="C_2_di" bpmnElement="C_2"><di:waypoint x="280" y="200" /><di:waypoint x="330" y="200" /></bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="C_3_di" bpmnElement="C_3"><di:waypoint x="455" y="200" /><di:waypoint x="505" y="200" /></bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="C_4_di" bpmnElement="C_4"><di:waypoint x="630" y="200" /><di:waypoint x="680" y="200" /></bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="C_5_di" bpmnElement="C_5"><di:waypoint x="805" y="200" /><di:waypoint x="855" y="200" /></bpmndi:BPMNEdge>
    </bpmndi:BPMNPlane>
  </bpmndi:BPMNDiagram>
</bpmn:definitions>`;

export const BPMN_XML_SKILL_PUBLISH = `<?xml version="1.0" encoding="UTF-8"?>
<bpmn:definitions xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
  xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
  xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
  xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
  xmlns:mcp="http://corp.internal/schema/mcp-bpmn"
  id="Defs_SkillPublish" targetNamespace="http://corp.internal/connector">
  <bpmn:process id="wf_skill_global_publish" name="平台标准 Skill 安全扫描与发布审批流" isExecutable="true">
    <bpmn:startEvent id="Start_Skill" name="Skill 提交发布">
      <bpmn:outgoing>SF_1</bpmn:outgoing>
    </bpmn:startEvent>
    <bpmn:serviceTask id="Task_SkillScan" name="磐舟 Skill 安全扫描" mcp:serviceAction="SKILL_SECURITY_SCAN">
      <bpmn:incoming>SF_1</bpmn:incoming>
      <bpmn:outgoing>SF_2</bpmn:outgoing>
    </bpmn:serviceTask>
    <bpmn:exclusiveGateway id="Gw_SkillMcp" name="含 MCP 联动?" default="SF_PureSkill">
      <bpmn:incoming>SF_2</bpmn:incoming>
      <bpmn:outgoing>SF_WithMcp</bpmn:outgoing>
      <bpmn:outgoing>SF_PureSkill</bpmn:outgoing>
    </bpmn:exclusiveGateway>
    <bpmn:userTask id="Task_SkillOrgReview" name="机构管理员初审"
      mcp:assigneeType="ROLE" mcp:assigneeValue="ORG_ADMIN" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="24">
      <bpmn:incoming>SF_WithMcp</bpmn:incoming>
      <bpmn:outgoing>SF_3</bpmn:outgoing>
    </bpmn:userTask>
    <bpmn:userTask id="Task_SkillTechReview" name="技术安全复核"
      mcp:assigneeType="ROLE" mcp:assigneeValue="TECH_REVIEWER" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="24">
      <bpmn:incoming>SF_3</bpmn:incoming>
      <bpmn:outgoing>SF_4</bpmn:outgoing>
    </bpmn:userTask>
    <bpmn:userTask id="Task_SkillQuickReview" name="机构审核单签"
      mcp:assigneeType="ROLE" mcp:assigneeValue="ORG_ADMIN,TECH_REVIEWER" mcp:approvalMode="SINGLE" mcp:enforceSoD="true" mcp:slaHours="12">
      <bpmn:incoming>SF_PureSkill</bpmn:incoming>
      <bpmn:outgoing>SF_5</bpmn:outgoing>
    </bpmn:userTask>
    <bpmn:serviceTask id="Task_SkillPublish" name="自动上架 Skill 广场" mcp:serviceAction="PUBLISH_SKILL_MARKET">
      <bpmn:incoming>SF_4</bpmn:incoming>
      <bpmn:incoming>SF_5</bpmn:incoming>
      <bpmn:outgoing>SF_6</bpmn:outgoing>
    </bpmn:serviceTask>
    <bpmn:endEvent id="End_Skill" name="Skill 上架完成">
      <bpmn:incoming>SF_6</bpmn:incoming>
    </bpmn:endEvent>
    <bpmn:sequenceFlow id="SF_1" sourceRef="Start_Skill" targetRef="Task_SkillScan" />
    <bpmn:sequenceFlow id="SF_2" sourceRef="Task_SkillScan" targetRef="Gw_SkillMcp" />
    <bpmn:sequenceFlow id="SF_WithMcp" name="含 MCP 联动" sourceRef="Gw_SkillMcp" targetRef="Task_SkillOrgReview">
      <bpmn:conditionExpression xsi:type="bpmn:tFormalExpression">\${skill.hasBoundMcp == true}</bpmn:conditionExpression>
    </bpmn:sequenceFlow>
    <bpmn:sequenceFlow id="SF_PureSkill" name="纯知识 SOP" sourceRef="Gw_SkillMcp" targetRef="Task_SkillQuickReview" />
    <bpmn:sequenceFlow id="SF_3" sourceRef="Task_SkillOrgReview" targetRef="Task_SkillTechReview" />
    <bpmn:sequenceFlow id="SF_4" sourceRef="Task_SkillTechReview" targetRef="Task_SkillPublish" />
    <bpmn:sequenceFlow id="SF_5" sourceRef="Task_SkillQuickReview" targetRef="Task_SkillPublish" />
    <bpmn:sequenceFlow id="SF_6" sourceRef="Task_SkillPublish" targetRef="End_Skill" />
  </bpmn:process>
  <bpmndi:BPMNDiagram id="BPMNDiagram_Skill">
    <bpmndi:BPMNPlane id="BPMNPlane_Skill" bpmnElement="wf_skill_global_publish">
      <bpmndi:BPMNShape id="Start_Skill_di" bpmnElement="Start_Skill"><dc:Bounds x="70" y="202" width="36" height="36" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="Task_SkillScan_di" bpmnElement="Task_SkillScan"><dc:Bounds x="150" y="180" width="130" height="80" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="Gw_SkillMcp_di" bpmnElement="Gw_SkillMcp" isMarkerVisible="true"><dc:Bounds x="325" y="195" width="50" height="50" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="Task_SkillOrgReview_di" bpmnElement="Task_SkillOrgReview"><dc:Bounds x="425" y="100" width="125" height="80" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="Task_SkillTechReview_di" bpmnElement="Task_SkillTechReview"><dc:Bounds x="595" y="100" width="125" height="80" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="Task_SkillQuickReview_di" bpmnElement="Task_SkillQuickReview"><dc:Bounds x="505" y="260" width="135" height="80" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="Task_SkillPublish_di" bpmnElement="Task_SkillPublish"><dc:Bounds x="775" y="180" width="135" height="80" /></bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="End_Skill_di" bpmnElement="End_Skill"><dc:Bounds x="960" y="202" width="36" height="36" /></bpmndi:BPMNShape>
      <bpmndi:BPMNEdge id="SF_1_di" bpmnElement="SF_1"><di:waypoint x="106" y="220" /><di:waypoint x="150" y="220" /></bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="SF_2_di" bpmnElement="SF_2"><di:waypoint x="280" y="220" /><di:waypoint x="325" y="220" /></bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="SF_WithMcp_di" bpmnElement="SF_WithMcp"><di:waypoint x="350" y="195" /><di:waypoint x="350" y="140" /><di:waypoint x="425" y="140" /></bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="SF_PureSkill_di" bpmnElement="SF_PureSkill"><di:waypoint x="350" y="245" /><di:waypoint x="350" y="300" /><di:waypoint x="505" y="300" /></bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="SF_3_di" bpmnElement="SF_3"><di:waypoint x="550" y="140" /><di:waypoint x="595" y="140" /></bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="SF_4_di" bpmnElement="SF_4"><di:waypoint x="720" y="140" /><di:waypoint x="748" y="140" /><di:waypoint x="748" y="220" /><di:waypoint x="775" y="220" /></bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="SF_5_di" bpmnElement="SF_5"><di:waypoint x="640" y="300" /><di:waypoint x="748" y="300" /><di:waypoint x="748" y="220" /><di:waypoint x="775" y="220" /></bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="SF_6_di" bpmnElement="SF_6"><di:waypoint x="910" y="220" /><di:waypoint x="960" y="220" /></bpmndi:BPMNEdge>
    </bpmndi:BPMNPlane>
  </bpmndi:BPMNDiagram>
</bpmn:definitions>`;

export const INITIAL_WORKFLOWS = [
  {
    id: "WF_GLOBAL_001",
    processKey: "wf_mcp_global_publish",
    name: "平台标准 MCP 发布审批流",
    description: "平台全局兜底审批流：机构初审后按 Remote/Local 分流执行自动连通探测或安全扫描，再由技术审核员复核后自动上架。",
    scopeType: "GLOBAL",
    scopeId: "ALL",
    scopeLabel: "平台全局 · 默认",
    triggerEvent: "MCP_CREATE_PUBLISH",
    version: 3,
    isDefault: true,
    status: "ACTIVE",
    chainPreview: "机构初审 → [Remote/Local] → 4步探测/安全扫描 → 技术复核 → 自动上架",
    bpmnXml: BPMN_XML_GLOBAL_PUBLISH,
    createdBy: "u_zhangwei",
    createdByName: "张伟",
    updatedAt: "2026-12-04 10:00",
  },
  {
    id: "WF_ORG_00601",
    processKey: "wf_00601_highrisk_dual",
    name: "信息技术中心高危双人会签流",
    description: "00601 机构默认审批流：含高危 HITL 工具时触发并行会签网关（技术安全复核 + 4步网关探测），普通工具直连探测发布。",
    scopeType: "ORG",
    scopeId: "00601",
    scopeLabel: "机构 00601 · 默认",
    triggerEvent: "MCP_CREATE_PUBLISH",
    version: 2,
    isDefault: true,
    status: "ACTIVE",
    chainPreview: "机构初审 → [含高危HITL] → 并行会签(技术+探测) → 自动同步网关",
    bpmnXml: BPMN_XML_HIGHRISK_DUAL,
    createdBy: "u_zhangwei",
    createdByName: "张伟",
    updatedAt: "2026-12-04 11:20",
  },
  {
    id: "WF_ORG_57101",
    processKey: "wf_57101_remote_fast",
    name: "浙江中台 Remote 快速发布流",
    description: "57101 浙江中台默认流程：省分机构初审通过后自动执行 4 步网关连通探测，再由技术安全复核后同步上架。",
    scopeType: "ORG",
    scopeId: "57101",
    scopeLabel: "机构 57101 · 默认",
    triggerEvent: "MCP_CREATE_PUBLISH",
    version: 2,
    isDefault: true,
    status: "ACTIVE",
    chainPreview: "省分初审 → 4步网关连通探测 → 技术安全复核 → 自动上架",
    bpmnXml: BPMN_XML_ZJ_REMOTE_FAST,
    createdBy: "u_chengong",
    createdByName: "陈工",
    updatedAt: "2026-12-04 09:40",
  },
  {
    id: "WF_USER_ZW",
    processKey: "wf_user_zhangwei_lite",
    name: "我的测试应用轻量审批流 (张伟)",
    description: "个人自定义流程草稿：适用于非高危内部效率插件，指定审批人单签并通过 4 步探测后自动发布。",
    scopeType: "USER",
    scopeId: "u_zhangwei",
    scopeLabel: "个人自定义",
    triggerEvent: "MCP_CREATE_PUBLISH",
    version: 1,
    isDefault: false,
    status: "DRAFT",
    chainPreview: "指定审批人(李娜) → 4步网关连通探测 → 自动同步网关",
    bpmnXml: BPMN_XML_USER_LITE,
    createdBy: "u_zhangwei",
    createdByName: "张伟",
    updatedAt: "2026-12-04 15:10",
  },
  {
    id: "WF_CHANGE_001",
    processKey: "wf_mcp_change_review",
    name: "MCP 变更影响面复核流程",
    description: "已发布 MCP 发起变更时自动通知受影响应用，依次经过机构管理员与技术复核后热更新网关路由。",
    scopeType: "GLOBAL",
    scopeId: "ALL",
    scopeLabel: "平台全局 · 默认",
    triggerEvent: "MCP_CHANGE",
    version: 1,
    isDefault: true,
    status: "ACTIVE",
    chainPreview: "影响面通知 → 机构审核 → 技术复核 → 热更新网关",
    bpmnXml: BPMN_XML_CHANGE_REVIEW,
    createdBy: "u_zhangwei",
    createdByName: "张伟",
    updatedAt: "2026-12-03 16:30",
  },
  {
    id: "WF_SKILL_GLOBAL_001",
    processKey: "wf_skill_global_publish",
    name: "平台标准 Skill 安全扫描与发布审批流",
    description: "Skill 提交发布后自动执行磐舟 Prompt 注入与脚本 AST 安全扫描，含 MCP 联动时强制加签技术安全复核，通过后自动同步上架至 Skill 广场。",
    scopeType: "GLOBAL",
    scopeId: "ALL",
    scopeLabel: "平台全局 · Skill 默认",
    triggerEvent: "SKILL_PUBLISH",
    version: 1,
    isDefault: true,
    status: "ACTIVE",
    chainPreview: "磐舟安全扫描 → [含 MCP 联动?] → 机构管理员初审 → 技术安全复核 → 自动上架 Skill 广场",
    bpmnXml: BPMN_XML_SKILL_PUBLISH,
    createdBy: "u_zhangwei",
    createdByName: "张伟",
    updatedAt: "2026-12-04 14:00",
  },
];

export const INITIAL_INSTANCES = [
  {
    instanceId: "WFI20261204001",
    orderNo: "MPB20261204001",
    mcpCode: "M5710100001",
    processDefId: "WF_ORG_57101",
    processName: "浙江中台 Remote 快速发布流",
    processVersion: 2,
    bpmnXmlSnapshot: BPMN_XML_ZJ_REMOTE_FAST,
    currentNodeIds: ["Task_ZJTech"],
    completedNodeIds: ["Start_ZJ", "Task_ZJOrg", "Task_ZJProbe"],
    rejectedNodeIds: [],
    contextJson: { invokeMode: "REMOTE", hasHighRiskTool: false, orgCode: "57101", categoryId: "ai", toolCount: 1 },
    status: "RUNNING",
    startedAt: "2026-12-04 10:15:00",
    endedAt: null,
  },
  {
    instanceId: "WFI20261204003",
    orderNo: "SKP20261204003",
    mcpCode: "S5710100007",
    processDefId: "WF_SKILL_GLOBAL_001",
    processName: "平台标准 Skill 安全扫描与发布审批流",
    processVersion: 1,
    bpmnXmlSnapshot: BPMN_XML_SKILL_PUBLISH,
    currentNodeIds: ["Task_SkillOrgReview"],
    completedNodeIds: ["Start_Skill", "Task_SkillScan", "Gw_SkillMcp"],
    rejectedNodeIds: [],
    contextJson: { assetType: "SKILL", hasBoundMcp: true, hasScripts: false, orgCode: "57101", categoryId: "compliance" },
    status: "RUNNING",
    startedAt: "2026-12-04 14:05:00",
    endedAt: null,
  },
];

export const INITIAL_TASK_LOGS = [
  {
    taskId: "WFT20261204001",
    instanceId: "WFI20261204001",
    orderNo: "MPB20261204001",
    nodeId: "Task_ZJOrg",
    nodeName: "省分机构初审",
    nodeType: "UserTask",
    assigneeId: "u_chenzong",
    assigneeName: "陈总 (机构管理员)",
    decision: "APPROVE",
    comment: "浙江中台内部业务刚需，同意提交网关连通性探测与技术复核",
    createdAt: "2026-12-04 10:28:12",
  },
  {
    taskId: "WFT20261204002",
    instanceId: "WFI20261204001",
    orderNo: "MPB20261204001",
    nodeId: "Task_ZJProbe",
    nodeName: "4步网关连通探测",
    nodeType: "ServiceTask",
    assigneeId: "SYSTEM",
    assigneeName: "MCP Gateway Probe",
    decision: "AUTO_PASS",
    comment: "TLS 1.3 / initialize / ping / tools/list 4步校验全部通过 (总耗时 82ms)",
    createdAt: "2026-12-04 10:28:15",
  },
  {
    taskId: "WFT20261204003",
    instanceId: "WFI20261204003",
    orderNo: "SKP20261204003",
    nodeId: "Task_SkillScan",
    nodeName: "磐舟 Skill 安全扫描",
    nodeType: "ServiceTask",
    assigneeId: "SYSTEM",
    assigneeName: "系统自动任务 (SKILL_SECURITY_SCAN)",
    decision: "AUTO_PASS",
    comment: "磐舟 Skill 安全扫描引擎 v3.2 通过：0 Prompt 注入风险 / 0 越权脚本命令 / 0 硬编码密钥",
    createdAt: "2026-12-04 14:05:04",
  },
];
