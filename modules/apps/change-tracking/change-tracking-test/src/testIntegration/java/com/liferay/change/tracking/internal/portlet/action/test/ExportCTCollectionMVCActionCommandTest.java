/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.change.tracking.internal.portlet.action.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.asset.kernel.model.AssetEntry;
import com.liferay.asset.kernel.service.AssetEntryLocalService;
import com.liferay.change.tracking.constants.CTPortletKeys;
import com.liferay.change.tracking.model.CTCollection;
import com.liferay.change.tracking.service.CTCollectionLocalService;
import com.liferay.change.tracking.service.CTCollectionService;
import com.liferay.change.tracking.service.CTEntryLocalService;
import com.liferay.data.engine.rest.dto.v2_0.DataDefinition;
import com.liferay.data.engine.rest.resource.v2_0.DataDefinitionResource;
import com.liferay.data.engine.rest.test.util.DataDefinitionTestUtil;
import com.liferay.exportimport.changeset.constants.ChangesetPortletKeys;
import com.liferay.exportimport.kernel.background.task.BackgroundTaskExecutorNames;
import com.liferay.exportimport.kernel.configuration.ExportImportConfigurationParameterMapFactory;
import com.liferay.exportimport.kernel.configuration.ExportImportConfigurationSettingsMapFactoryUtil;
import com.liferay.exportimport.kernel.configuration.constants.ExportImportConfigurationConstants;
import com.liferay.exportimport.kernel.lar.ExportImportDateUtil;
import com.liferay.exportimport.kernel.lar.ExportImportPathUtil;
import com.liferay.exportimport.kernel.lar.PortletDataHandlerKeys;
import com.liferay.exportimport.kernel.model.ExportImportConfiguration;
import com.liferay.exportimport.kernel.service.ExportImportConfigurationLocalService;
import com.liferay.exportimport.kernel.service.ExportImportServiceUtil;
import com.liferay.journal.constants.JournalArticleConstants;
import com.liferay.journal.constants.JournalFolderConstants;
import com.liferay.journal.model.JournalArticle;
import com.liferay.journal.service.JournalArticleLocalService;
import com.liferay.journal.test.util.JournalTestUtil;
import com.liferay.layout.admin.constants.LayoutAdminPortletKeys;
import com.liferay.layout.test.util.LayoutTestUtil;
import com.liferay.petra.lang.SafeCloseable;
import com.liferay.petra.string.StringBundler;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.kernel.backgroundtask.BackgroundTask;
import com.liferay.portal.kernel.backgroundtask.BackgroundTaskManagerUtil;
import com.liferay.portal.kernel.backgroundtask.constants.BackgroundTaskConstants;
import com.liferay.portal.kernel.change.tracking.CTCollectionThreadLocal;
import com.liferay.portal.kernel.json.JSONUtil;
import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.model.Layout;
import com.liferay.portal.kernel.model.ResourceConstants;
import com.liferay.portal.kernel.model.Role;
import com.liferay.portal.kernel.model.StagedModel;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.model.role.RoleConstants;
import com.liferay.portal.kernel.portlet.bridges.mvc.MVCActionCommand;
import com.liferay.portal.kernel.repository.model.FileEntry;
import com.liferay.portal.kernel.security.permission.ActionKeys;
import com.liferay.portal.kernel.security.permission.PermissionChecker;
import com.liferay.portal.kernel.security.permission.PermissionCheckerFactoryUtil;
import com.liferay.portal.kernel.security.permission.PermissionThreadLocal;
import com.liferay.portal.kernel.service.CompanyLocalService;
import com.liferay.portal.kernel.service.LayoutLocalService;
import com.liferay.portal.kernel.service.ResourcePermissionLocalService;
import com.liferay.portal.kernel.service.UserLocalService;
import com.liferay.portal.kernel.service.permission.GroupPermissionUtil;
import com.liferay.portal.kernel.servlet.SessionErrors;
import com.liferay.portal.kernel.test.portlet.MockLiferayPortletActionRequest;
import com.liferay.portal.kernel.test.portlet.MockLiferayPortletActionResponse;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.rule.DeleteAfterTestRun;
import com.liferay.portal.kernel.test.util.GroupTestUtil;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.test.util.RoleTestUtil;
import com.liferay.portal.kernel.test.util.ServiceContextTestUtil;
import com.liferay.portal.kernel.test.util.TestPropsValues;
import com.liferay.portal.kernel.test.util.UserTestUtil;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.FileUtil;
import com.liferay.portal.kernel.util.GetterUtil;
import com.liferay.portal.kernel.util.HashMapBuilder;
import com.liferay.portal.kernel.util.JavaConstants;
import com.liferay.portal.kernel.util.LocaleUtil;
import com.liferay.portal.kernel.util.MapUtil;
import com.liferay.portal.kernel.util.Portal;
import com.liferay.portal.kernel.util.Validator;
import com.liferay.portal.kernel.util.WebKeys;
import com.liferay.portal.kernel.workflow.WorkflowConstants;
import com.liferay.portal.kernel.zip.ZipReader;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;
import com.liferay.portal.test.rule.PermissionCheckerMethodTestRule;

import java.io.InputStream;
import java.io.Serializable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.Assert;
import org.junit.Before;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * @author David Truong
 */
@RunWith(Arquillian.class)
public class ExportCTCollectionMVCActionCommandTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new AggregateTestRule(
			new LiferayIntegrationTestRule(),
			PermissionCheckerMethodTestRule.INSTANCE);

	@Before
	public void setUp() throws Exception {
		_ctCollection = _addCTCollection(TestPropsValues.getUserId());
		_group1 = GroupTestUtil.addGroup();
		_group2 = GroupTestUtil.addGroup();
	}

	@Test
	public void testProcessActionWithEmptyPublication() throws Exception {
		MockLiferayPortletActionRequest mockLiferayPortletActionRequest =
			_processAction(_ctCollection.getCtCollectionId());

		Assert.assertTrue(
			SessionErrors.contains(
				mockLiferayPortletActionRequest, "noChanges"));

		_assertNoBackgroundTasks(_group1.getGroupId(), _group2.getGroupId());
	}

	@Test
	public void testProcessActionWithLayoutsAcrossSites() throws Exception {
		Layout contentLayout = null;
		Layout group2Layout = null;
		Layout privateLayout = null;
		Layout publicLayout = null;

		try (SafeCloseable safeCloseable =
				CTCollectionThreadLocal.setCTCollectionIdWithSafeCloseable(
					_ctCollection.getCtCollectionId())) {

			publicLayout = LayoutTestUtil.addTypePortletLayout(_group1);
			privateLayout = LayoutTestUtil.addTypePortletLayout(_group1, true);
			contentLayout = LayoutTestUtil.addTypeContentPublishedLayout(
				_group1, RandomTestUtil.randomString(),
				WorkflowConstants.STATUS_APPROVED);
			group2Layout = LayoutTestUtil.addTypePortletLayout(_group2);
		}

		_publish(_ctCollection);

		_processAction(_ctCollection.getCtCollectionId());

		List<BackgroundTask> layoutBackgroundTasks1 = _getLayoutBackgroundTasks(
			_group1.getGroupId());

		Assert.assertEquals(
			layoutBackgroundTasks1.toString(), 2,
			layoutBackgroundTasks1.size());

		_assertLayoutBackgroundTask(
			_getBackgroundTask(layoutBackgroundTasks1, false),
			_group1.getGroupId(), false, publicLayout.getLayoutId(),
			contentLayout.getLayoutId());
		_assertLayoutBackgroundTask(
			_getBackgroundTask(layoutBackgroundTasks1, true),
			_group1.getGroupId(), true, privateLayout.getLayoutId());

		List<BackgroundTask> layoutBackgroundTasks2 = _getLayoutBackgroundTasks(
			_group2.getGroupId());

		_assertLayoutBackgroundTask(
			layoutBackgroundTasks2.get(0), _group2.getGroupId(), false,
			group2Layout.getLayoutId());

		Assert.assertEquals(
			layoutBackgroundTasks2.toString(), 1,
			layoutBackgroundTasks2.size());

		List<BackgroundTask> changesetBackgroundTasks1 =
			_getChangesetBackgroundTasks(_group1.getGroupId());

		Assert.assertEquals(
			changesetBackgroundTasks1.toString(), 0,
			changesetBackgroundTasks1.size());

		List<BackgroundTask> changesetBackgroundTasks2 =
			_getChangesetBackgroundTasks(_group2.getGroupId());

		Assert.assertEquals(
			changesetBackgroundTasks2.toString(), 0,
			changesetBackgroundTasks2.size());
	}

	@Test
	public void testProcessActionWithMissingSitePermission() throws Exception {
		_user = UserTestUtil.addUser();

		_role = RoleTestUtil.addRole(RoleConstants.TYPE_REGULAR);

		_resourcePermissionLocalService.setResourcePermissions(
			TestPropsValues.getCompanyId(), Group.class.getName(),
			ResourceConstants.SCOPE_INDIVIDUAL,
			String.valueOf(_group1.getGroupId()), _role.getRoleId(),
			new String[] {ActionKeys.EXPORT_IMPORT_PORTLET_INFO});

		_userLocalService.addRoleUser(_role.getRoleId(), _user);

		CTCollection ctCollection = _addCTCollection(_user.getUserId());

		try (SafeCloseable safeCloseable =
				CTCollectionThreadLocal.setCTCollectionIdWithSafeCloseable(
					ctCollection.getCtCollectionId())) {

			JournalTestUtil.addArticle(
				_group1.getGroupId(), RandomTestUtil.randomString(),
				RandomTestUtil.randomString());
			JournalTestUtil.addArticle(
				_group2.getGroupId(), RandomTestUtil.randomString(),
				RandomTestUtil.randomString());
		}

		_publish(ctCollection);

		PermissionChecker permissionChecker =
			PermissionCheckerFactoryUtil.create(_user);

		Assert.assertTrue(
			GroupPermissionUtil.contains(
				permissionChecker, _group1.getGroupId(),
				ActionKeys.EXPORT_IMPORT_PORTLET_INFO));
		Assert.assertFalse(
			GroupPermissionUtil.contains(
				permissionChecker, _group2.getGroupId(),
				ActionKeys.EXPORT_IMPORT_PORTLET_INFO));

		PermissionChecker originalPermissionChecker =
			PermissionThreadLocal.getPermissionChecker();

		try {
			PermissionThreadLocal.setPermissionChecker(permissionChecker);

			MockLiferayPortletActionRequest mockLiferayPortletActionRequest =
				_processAction(
					ctCollection.getCtCollectionId(), permissionChecker, _user);

			Assert.assertTrue(
				SessionErrors.contains(
					mockLiferayPortletActionRequest, "exportPermission"));
		}
		finally {
			PermissionThreadLocal.setPermissionChecker(
				originalPermissionChecker);
		}

		_assertNoBackgroundTasks(_group1.getGroupId(), _group2.getGroupId());
	}

	@Test
	public void testProcessActionWithMixedAssets() throws Exception {
		JournalArticle journalArticle2 = JournalTestUtil.addArticle(
			_group1.getGroupId(), RandomTestUtil.randomString(),
			RandomTestUtil.randomString());

		DataDefinition dataDefinition = _addDataDefinition(_group1);

		JournalArticle journalArticle3 = _addJournalArticle(
			dataDefinition, _group1, "{}");

		JournalArticle journalArticle1 = null;
		Layout layout = null;

		try (SafeCloseable safeCloseable =
				CTCollectionThreadLocal.setCTCollectionIdWithSafeCloseable(
					_ctCollection.getCtCollectionId())) {

			journalArticle1 = _addJournalArticle(
				dataDefinition, _group1,
				_getArticleReferenceJSON(journalArticle3));
			layout = LayoutTestUtil.addTypePortletLayout(_group1);
		}

		_publish(_ctCollection);

		_processAction(_ctCollection.getCtCollectionId());

		List<BackgroundTask> layoutBackgroundTasks = _getLayoutBackgroundTasks(
			_group1.getGroupId());

		BackgroundTask layoutBackgroundTask = layoutBackgroundTasks.get(0);

		_assertLayoutBackgroundTask(
			layoutBackgroundTask, _group1.getGroupId(), false,
			layout.getLayoutId());

		Assert.assertFalse(_hasEntry(layoutBackgroundTask, journalArticle2));

		Assert.assertEquals(
			layoutBackgroundTasks.toString(), 1, layoutBackgroundTasks.size());

		List<BackgroundTask> changesetBackgroundTasks =
			_getChangesetBackgroundTasks(_group1.getGroupId());

		BackgroundTask changesetBackgroundTask = changesetBackgroundTasks.get(
			0);

		_assertChangesetBackgroundTask(
			changesetBackgroundTask, _group1.getGroupId());

		Assert.assertTrue(_hasEntry(changesetBackgroundTask, journalArticle1));
		Assert.assertFalse(_hasEntry(changesetBackgroundTask, journalArticle2));
		Assert.assertTrue(_hasEntry(changesetBackgroundTask, journalArticle3));

		Assert.assertEquals(
			changesetBackgroundTasks.toString(), 1,
			changesetBackgroundTasks.size());
	}

	@Test
	public void testProcessActionWithPermissionsOnly() throws Exception {
		_role = RoleTestUtil.addRole(RoleConstants.TYPE_REGULAR);

		try (SafeCloseable safeCloseable =
				CTCollectionThreadLocal.setCTCollectionIdWithSafeCloseable(
					_ctCollection.getCtCollectionId())) {

			_resourcePermissionLocalService.setResourcePermissions(
				TestPropsValues.getCompanyId(), Group.class.getName(),
				ResourceConstants.SCOPE_INDIVIDUAL,
				String.valueOf(_group1.getGroupId()), _role.getRoleId(),
				new String[] {ActionKeys.VIEW});
		}

		int ctEntriesCount = _ctEntryLocalService.getCTCollectionCTEntriesCount(
			_ctCollection.getCtCollectionId());

		Assert.assertTrue(ctEntriesCount > 0);

		MockLiferayPortletActionRequest mockLiferayPortletActionRequest =
			_processAction(_ctCollection.getCtCollectionId());

		Assert.assertTrue(
			SessionErrors.contains(
				mockLiferayPortletActionRequest, "noChanges"));

		_assertNoBackgroundTasks(_group1.getGroupId(), _group2.getGroupId());
	}

	@Test
	public void testProcessActionWithReimport() throws Exception {
		JournalArticle journalArticle = null;
		Layout layout = null;

		try (SafeCloseable safeCloseable =
				CTCollectionThreadLocal.setCTCollectionIdWithSafeCloseable(
					_ctCollection.getCtCollectionId())) {

			journalArticle = JournalTestUtil.addArticle(
				_group1.getGroupId(), RandomTestUtil.randomString(),
				RandomTestUtil.randomString());
			layout = LayoutTestUtil.addTypePortletLayout(_group1);
		}

		_publish(_ctCollection);

		_processAction(_ctCollection.getCtCollectionId());

		List<BackgroundTask> layoutBackgroundTasks = _getLayoutBackgroundTasks(
			_group1.getGroupId());

		Assert.assertEquals(
			layoutBackgroundTasks.toString(), 1, layoutBackgroundTasks.size());

		List<BackgroundTask> changesetBackgroundTasks =
			_getChangesetBackgroundTasks(_group1.getGroupId());

		Assert.assertEquals(
			changesetBackgroundTasks.toString(), 1,
			changesetBackgroundTasks.size());

		_group3 = GroupTestUtil.addGroup();

		Layout group3Layout = LayoutTestUtil.addTypePortletLayout(_group3);

		_importChangeset(
			changesetBackgroundTasks.get(0), _group3.getGroupId(),
			group3Layout.getPlid());

		_importLayouts(layoutBackgroundTasks.get(0), _group3.getGroupId());

		Assert.assertNotNull(
			_journalArticleLocalService.fetchJournalArticleByUuidAndGroupId(
				journalArticle.getUuid(), _group3.getGroupId()));
		Assert.assertNotNull(
			_layoutLocalService.fetchLayoutByFriendlyURL(
				_group3.getGroupId(), false, layout.getFriendlyURL()));
	}

	@Test
	public void testProcessActionWithUserInsideOpenPublication()
		throws Exception {

		JournalArticle journalArticle = null;

		try (SafeCloseable safeCloseable =
				CTCollectionThreadLocal.setCTCollectionIdWithSafeCloseable(
					_ctCollection.getCtCollectionId())) {

			journalArticle = JournalTestUtil.addArticle(
				_group1.getGroupId(), RandomTestUtil.randomString(),
				RandomTestUtil.randomString());
		}

		_publish(_ctCollection);

		CTCollection openCTCollection = _addCTCollection(
			TestPropsValues.getUserId());

		try (SafeCloseable safeCloseable =
				CTCollectionThreadLocal.setCTCollectionIdWithSafeCloseable(
					openCTCollection.getCtCollectionId())) {

			_journalArticleLocalService.deleteArticle(journalArticle);

			MockLiferayPortletActionRequest mockLiferayPortletActionRequest =
				_processAction(_ctCollection.getCtCollectionId());

			Assert.assertFalse(
				SessionErrors.contains(
					mockLiferayPortletActionRequest, "noChanges"));
		}

		List<BackgroundTask> changesetBackgroundTasks =
			_getChangesetBackgroundTasks(_group1.getGroupId());

		Assert.assertTrue(
			_hasEntry(changesetBackgroundTasks.get(0), journalArticle));
		Assert.assertEquals(
			changesetBackgroundTasks.toString(), 1,
			changesetBackgroundTasks.size());
	}

	@Test
	public void testProcessActionWithWebContentOnly() throws Exception {
		JournalArticle journalArticle = JournalTestUtil.addArticle(
			_group1.getGroupId(), RandomTestUtil.randomString(),
			RandomTestUtil.randomString());

		try (SafeCloseable safeCloseable =
				CTCollectionThreadLocal.setCTCollectionIdWithSafeCloseable(
					_ctCollection.getCtCollectionId())) {

			journalArticle = JournalTestUtil.updateArticle(
				journalArticle, RandomTestUtil.randomString());
		}

		_publish(_ctCollection);

		JournalArticle currentJournalArticle = JournalTestUtil.updateArticle(
			journalArticle, RandomTestUtil.randomString(),
			journalArticle.getContent(), true, true,
			ServiceContextTestUtil.getServiceContext(_group1.getGroupId()));

		_processAction(_ctCollection.getCtCollectionId());

		List<BackgroundTask> layoutBackgroundTasks = _getLayoutBackgroundTasks(
			_group1.getGroupId());

		Assert.assertEquals(
			layoutBackgroundTasks.toString(), 0, layoutBackgroundTasks.size());

		List<BackgroundTask> changesetBackgroundTasks =
			_getChangesetBackgroundTasks(_group1.getGroupId());

		BackgroundTask changesetBackgroundTask = changesetBackgroundTasks.get(
			0);

		Assert.assertTrue(
			_hasEntry(changesetBackgroundTask, currentJournalArticle));
		Assert.assertFalse(_hasEntry(changesetBackgroundTask, journalArticle));

		Assert.assertEquals(
			changesetBackgroundTasks.toString(), 1,
			changesetBackgroundTasks.size());
	}

	private CTCollection _addCTCollection(long userId) throws Exception {
		CTCollection ctCollection = _ctCollectionLocalService.addCTCollection(
			null, TestPropsValues.getCompanyId(), userId, 0,
			RandomTestUtil.randomString(), null);

		_ctCollections.add(ctCollection);

		return ctCollection;
	}

	private DataDefinition _addDataDefinition(Group group) throws Exception {
		return DataDefinitionTestUtil.addDataDefinition(
			"journal", _dataDefinitionResourceFactory, group.getGroupId(),
			new String(
				FileUtil.getBytes(
					getClass(),
					"dependencies/journal_article_field_data_definition.json")),
			TestPropsValues.getUser());
	}

	private JournalArticle _addJournalArticle(
			DataDefinition dataDefinition, Group group, String referenceJSON)
		throws Exception {

		return JournalTestUtil.addArticleWithXMLContent(
			group.getGroupId(), JournalFolderConstants.DEFAULT_PARENT_FOLDER_ID,
			JournalArticleConstants.CLASS_NAME_ID_DEFAULT,
			StringBundler.concat(
				"<?xml version=\"1.0\"?>",
				"<root available-locales=\"en_US\" default-locale=\"en_US\" ",
				"version=\"1.0\">",
				"<dynamic-element field-reference=\"JournalArticle45391501\" ",
				"index-type=\"keyword\" instance-id=\"",
				RandomTestUtil.randomString(),
				"\" name=\"JournalArticle45391501\" type=\"journal_article\">",
				"<dynamic-content language-id=\"en_US\"><![CDATA[",
				referenceJSON,
				"]]></dynamic-content></dynamic-element></root>"),
			dataDefinition.getDataDefinitionKey(), null, LocaleUtil.US);
	}

	private void _assertChangesetBackgroundTask(
			BackgroundTask backgroundTask, long groupId)
		throws Exception {

		Map<String, Serializable> settingsMap = _getSettingsMap(backgroundTask);

		Assert.assertEquals(
			ChangesetPortletKeys.CHANGESET,
			MapUtil.getString(settingsMap, "portletId"));
		Assert.assertEquals(
			groupId, MapUtil.getLong(settingsMap, "sourceGroupId"));

		_assertParameterMap(
			_getParameterMap(backgroundTask), ChangesetPortletKeys.CHANGESET);
	}

	private void _assertLayoutBackgroundTask(
			BackgroundTask backgroundTask, long groupId, boolean privateLayout,
			long... layoutIds)
		throws Exception {

		Map<String, Serializable> settingsMap = _getSettingsMap(backgroundTask);

		Assert.assertArrayEquals(
			layoutIds, GetterUtil.getLongValues(settingsMap.get("layoutIds")));
		Assert.assertEquals(
			privateLayout, MapUtil.getBoolean(settingsMap, "privateLayout"));
		Assert.assertEquals(
			groupId, MapUtil.getLong(settingsMap, "sourceGroupId"));

		_assertParameterMap(
			_getParameterMap(backgroundTask),
			LayoutAdminPortletKeys.LAYOUT_SET_LAYOUTS);
	}

	private void _assertNoBackgroundTasks(long... groupIds) throws Exception {
		for (long groupId : groupIds) {
			List<BackgroundTask> changesetBackgroundTasks =
				_getChangesetBackgroundTasks(groupId);

			Assert.assertEquals(
				changesetBackgroundTasks.toString(), 0,
				changesetBackgroundTasks.size());

			List<BackgroundTask> layoutBackgroundTasks =
				_getLayoutBackgroundTasks(groupId);

			Assert.assertEquals(
				layoutBackgroundTasks.toString(), 0,
				layoutBackgroundTasks.size());
		}
	}

	private void _assertParameterMap(
		Map<String, String[]> parameterMap, String portletId) {

		Assert.assertArrayEquals(
			new String[] {Boolean.FALSE.toString()},
			parameterMap.get(PortletDataHandlerKeys.DELETIONS));
		Assert.assertArrayEquals(
			new String[] {Boolean.TRUE.toString()},
			parameterMap.get(PortletDataHandlerKeys.PERMISSIONS));
		Assert.assertArrayEquals(
			new String[] {Boolean.TRUE.toString()},
			parameterMap.get(PortletDataHandlerKeys.PORTLET_DATA));
		Assert.assertArrayEquals(
			new String[] {Boolean.TRUE.toString()},
			parameterMap.get(
				PortletDataHandlerKeys.PORTLET_DATA + StringPool.UNDERLINE +
					portletId));
		Assert.assertArrayEquals(
			new String[] {Boolean.FALSE.toString()},
			parameterMap.get(PortletDataHandlerKeys.PORTLET_DATA_ALL));
		Assert.assertArrayEquals(
			new String[] {ExportImportDateUtil.RANGE_ALL},
			parameterMap.get(ExportImportDateUtil.RANGE));
	}

	private String _getArticleReferenceJSON(JournalArticle journalArticle)
		throws Exception {

		AssetEntry assetEntry = _assetEntryLocalService.getEntry(
			JournalArticle.class.getName(),
			journalArticle.getResourcePrimKey());

		return JSONUtil.put(
			"assetEntryId", assetEntry.getEntryId()
		).put(
			"className", JournalArticle.class.getName()
		).put(
			"classNameId", _portal.getClassNameId(JournalArticle.class)
		).put(
			"classPK", journalArticle.getResourcePrimKey()
		).put(
			"type", "Web Content Article"
		).toString();
	}

	private BackgroundTask _getBackgroundTask(
			List<BackgroundTask> backgroundTasks, boolean privateLayout)
		throws Exception {

		for (BackgroundTask backgroundTask : backgroundTasks) {
			Map<String, Serializable> settingsMap = _getSettingsMap(
				backgroundTask);

			if (privateLayout == MapUtil.getBoolean(
					settingsMap, "privateLayout")) {

				return backgroundTask;
			}
		}

		return null;
	}

	private List<BackgroundTask> _getBackgroundTasks(
		String backgroundTaskExecutorName, long groupId) {

		List<BackgroundTask> backgroundTasks =
			BackgroundTaskManagerUtil.getBackgroundTasks(
				groupId, backgroundTaskExecutorName);

		for (BackgroundTask backgroundTask : backgroundTasks) {
			Assert.assertEquals(
				BackgroundTaskConstants.STATUS_SUCCESSFUL,
				backgroundTask.getStatus());
		}

		return backgroundTasks;
	}

	private List<BackgroundTask> _getChangesetBackgroundTasks(long groupId) {
		return _getBackgroundTasks(
			BackgroundTaskExecutorNames.PORTLET_EXPORT_BACKGROUND_TASK_EXECUTOR,
			groupId);
	}

	private FileEntry _getFileEntry(BackgroundTask backgroundTask)
		throws Exception {

		List<FileEntry> fileEntries =
			backgroundTask.getAttachmentsFileEntries();

		Assert.assertEquals(fileEntries.toString(), 1, fileEntries.size());

		return fileEntries.get(0);
	}

	private List<BackgroundTask> _getLayoutBackgroundTasks(long groupId) {
		return _getBackgroundTasks(
			BackgroundTaskExecutorNames.LAYOUT_EXPORT_BACKGROUND_TASK_EXECUTOR,
			groupId);
	}

	private Map<String, String[]> _getParameterMap(
			BackgroundTask backgroundTask)
		throws Exception {

		Map<String, Serializable> settingsMap = _getSettingsMap(backgroundTask);

		return (Map<String, String[]>)settingsMap.get("parameterMap");
	}

	private Map<String, Serializable> _getSettingsMap(
			BackgroundTask backgroundTask)
		throws Exception {

		ExportImportConfiguration exportImportConfiguration =
			_exportImportConfigurationLocalService.getExportImportConfiguration(
				MapUtil.getLong(
					backgroundTask.getTaskContextMap(),
					"exportImportConfigurationId"));

		return exportImportConfiguration.getSettingsMap();
	}

	private boolean _hasEntry(
			BackgroundTask backgroundTask, StagedModel stagedModel)
		throws Exception {

		FileEntry fileEntry = _getFileEntry(backgroundTask);

		try (ZipReader zipReader = new ZipReader(
				fileEntry.getContentStream())) {

			return Validator.isNotNull(
				zipReader.getEntryAsString(
					ExportImportPathUtil.getModelPath(stagedModel)));
		}
	}

	private void _importChangeset(
			BackgroundTask backgroundTask, long groupId, long plid)
		throws Exception {

		Map<String, String[]> parameterMap =
			_exportImportConfigurationParameterMapFactory.buildParameterMap(
				HashMapBuilder.put(
					PortletDataHandlerKeys.PORTLET_DATA,
					new String[] {Boolean.TRUE.toString()}
				).put(
					PortletDataHandlerKeys.PORTLET_DATA + StringPool.UNDERLINE +
						ChangesetPortletKeys.CHANGESET,
					new String[] {Boolean.TRUE.toString()}
				).build());

		User user = TestPropsValues.getUser();

		ExportImportConfiguration exportImportConfiguration =
			_exportImportConfigurationLocalService.
				addDraftExportImportConfiguration(
					user.getUserId(),
					ExportImportConfigurationConstants.TYPE_IMPORT_PORTLET,
					ExportImportConfigurationSettingsMapFactoryUtil.
						buildImportPortletSettingsMap(
							user, plid, groupId, ChangesetPortletKeys.CHANGESET,
							parameterMap));

		FileEntry fileEntry = _getFileEntry(backgroundTask);

		try (InputStream inputStream = fileEntry.getContentStream()) {
			ExportImportServiceUtil.importPortletInfo(
				exportImportConfiguration, inputStream);
		}
	}

	private void _importLayouts(BackgroundTask backgroundTask, long groupId)
		throws Exception {

		User user = TestPropsValues.getUser();

		ExportImportConfiguration exportImportConfiguration =
			_exportImportConfigurationLocalService.
				addDraftExportImportConfiguration(
					user.getUserId(),
					ExportImportConfigurationConstants.TYPE_IMPORT_LAYOUT,
					ExportImportConfigurationSettingsMapFactoryUtil.
						buildImportLayoutSettingsMap(
							user, groupId, false, null,
							_getParameterMap(backgroundTask)));

		FileEntry fileEntry = _getFileEntry(backgroundTask);

		try (InputStream inputStream = fileEntry.getContentStream()) {
			ExportImportServiceUtil.importLayouts(
				exportImportConfiguration, inputStream);
		}
	}

	private MockLiferayPortletActionRequest _processAction(long ctCollectionId)
		throws Exception {

		return _processAction(
			ctCollectionId, PermissionThreadLocal.getPermissionChecker(),
			TestPropsValues.getUser());
	}

	private MockLiferayPortletActionRequest _processAction(
			long ctCollectionId, PermissionChecker permissionChecker, User user)
		throws Exception {

		MockLiferayPortletActionRequest mockLiferayPortletActionRequest =
			new MockLiferayPortletActionRequest();

		mockLiferayPortletActionRequest.setAttribute(
			JavaConstants.JAKARTA_PORTLET_RESPONSE,
			new MockLiferayPortletActionResponse());
		mockLiferayPortletActionRequest.setAttribute(
			WebKeys.PORTLET_ID, CTPortletKeys.PUBLICATIONS);

		ThemeDisplay themeDisplay = new ThemeDisplay();

		themeDisplay.setCompany(
			_companyLocalService.getCompany(TestPropsValues.getCompanyId()));
		themeDisplay.setPermissionChecker(permissionChecker);
		themeDisplay.setPlid(
			_portal.getControlPanelPlid(TestPropsValues.getCompanyId()));
		themeDisplay.setUser(user);

		mockLiferayPortletActionRequest.setAttribute(
			WebKeys.THEME_DISPLAY, themeDisplay);

		mockLiferayPortletActionRequest.setParameter(
			"ctCollectionId", String.valueOf(ctCollectionId));

		_mvcActionCommand.processAction(
			mockLiferayPortletActionRequest,
			new MockLiferayPortletActionResponse());

		return mockLiferayPortletActionRequest;
	}

	private void _publish(CTCollection ctCollection) throws Exception {
		_ctCollectionService.publishCTCollection(
			TestPropsValues.getUserId(), ctCollection.getCtCollectionId());
	}

	@Inject
	private AssetEntryLocalService _assetEntryLocalService;

	@Inject
	private CompanyLocalService _companyLocalService;

	private CTCollection _ctCollection;

	@Inject
	private CTCollectionLocalService _ctCollectionLocalService;

	@Inject
	private CTCollectionService _ctCollectionService;

	@DeleteAfterTestRun
	private final List<CTCollection> _ctCollections = new ArrayList<>();

	@Inject
	private CTEntryLocalService _ctEntryLocalService;

	@Inject
	private DataDefinitionResource.Factory _dataDefinitionResourceFactory;

	@Inject
	private ExportImportConfigurationLocalService
		_exportImportConfigurationLocalService;

	@Inject
	private ExportImportConfigurationParameterMapFactory
		_exportImportConfigurationParameterMapFactory;

	@DeleteAfterTestRun
	private Group _group1;

	@DeleteAfterTestRun
	private Group _group2;

	@DeleteAfterTestRun
	private Group _group3;

	@Inject
	private JournalArticleLocalService _journalArticleLocalService;

	@Inject
	private LayoutLocalService _layoutLocalService;

	@Inject(filter = "mvc.command.name=/change_tracking/export_ct_collection")
	private MVCActionCommand _mvcActionCommand;

	@Inject
	private Portal _portal;

	@Inject
	private ResourcePermissionLocalService _resourcePermissionLocalService;

	@DeleteAfterTestRun
	private Role _role;

	@DeleteAfterTestRun
	private User _user;

	@Inject
	private UserLocalService _userLocalService;

}