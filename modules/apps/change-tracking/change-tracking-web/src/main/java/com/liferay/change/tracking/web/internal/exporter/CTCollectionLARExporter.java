/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.change.tracking.web.internal.exporter;

import com.liferay.asset.kernel.AssetRendererFactoryRegistryUtil;
import com.liferay.asset.kernel.model.AssetRendererFactory;
import com.liferay.change.tracking.model.CTEntry;
import com.liferay.change.tracking.service.CTEntryLocalService;
import com.liferay.exportimport.changeset.Changeset;
import com.liferay.exportimport.changeset.ChangesetManager;
import com.liferay.exportimport.changeset.constants.ChangesetPortletKeys;
import com.liferay.exportimport.kernel.configuration.ExportImportConfigurationParameterMapFactory;
import com.liferay.exportimport.kernel.configuration.ExportImportConfigurationSettingsMapFactory;
import com.liferay.exportimport.kernel.configuration.constants.ExportImportConfigurationConstants;
import com.liferay.exportimport.kernel.lar.ExportImportDateUtil;
import com.liferay.exportimport.kernel.lar.ExportImportHelper;
import com.liferay.exportimport.kernel.lar.PortletDataHandlerKeys;
import com.liferay.exportimport.kernel.lar.StagedModelDataHandler;
import com.liferay.exportimport.kernel.lar.StagedModelDataHandlerRegistryUtil;
import com.liferay.exportimport.kernel.model.ExportImportConfiguration;
import com.liferay.exportimport.kernel.service.ExportImportConfigurationLocalService;
import com.liferay.exportimport.kernel.service.ExportImportService;
import com.liferay.exportimport.staged.model.repository.StagedModelRepository;
import com.liferay.exportimport.staged.model.repository.StagedModelRepositoryRegistryUtil;
import com.liferay.journal.model.JournalArticle;
import com.liferay.journal.service.JournalArticleLocalService;
import com.liferay.knowledge.base.model.KBArticle;
import com.liferay.knowledge.base.service.KBArticleLocalService;
import com.liferay.layout.admin.constants.LayoutAdminPortletKeys;
import com.liferay.petra.lang.SafeCloseable;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.kernel.change.tracking.CTCollectionThreadLocal;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.model.Layout;
import com.liferay.portal.kernel.model.Portlet;
import com.liferay.portal.kernel.model.StagedGroupedModel;
import com.liferay.portal.kernel.model.StagedModel;
import com.liferay.portal.kernel.model.TrashedModel;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.model.WorkflowedModel;
import com.liferay.portal.kernel.security.auth.PrincipalException;
import com.liferay.portal.kernel.security.permission.ActionKeys;
import com.liferay.portal.kernel.security.permission.PermissionChecker;
import com.liferay.portal.kernel.security.permission.PermissionThreadLocal;
import com.liferay.portal.kernel.service.LayoutLocalService;
import com.liferay.portal.kernel.service.PortletLocalService;
import com.liferay.portal.kernel.service.UserLocalService;
import com.liferay.portal.kernel.service.permission.GroupPermissionUtil;
import com.liferay.portal.kernel.util.ArrayUtil;
import com.liferay.portal.kernel.util.HashMapBuilder;
import com.liferay.portal.kernel.util.Portal;
import com.liferay.portal.kernel.workflow.WorkflowConstants;
import com.liferay.wiki.model.WikiPage;
import com.liferay.wiki.service.WikiPageLocalService;

import java.io.Serializable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * @author David Truong
 */
@Component(service = CTCollectionLARExporter.class)
public class CTCollectionLARExporter {

	public int exportInBackground(long ctCollectionId, long plid, long userId)
		throws PortalException {

		try (SafeCloseable safeCloseable =
				CTCollectionThreadLocal.setProductionModeWithSafeCloseable()) {

			Map<LayoutSetKey, Set<Long>> layoutIdsMap = new TreeMap<>();
			Set<String> stagedModelKeys = new HashSet<>();
			Map<Long, List<StagedModel>> stagedModelsMap = new TreeMap<>();

			long layoutClassNameId = _portal.getClassNameId(Layout.class);
			User user = _userLocalService.getUser(userId);

			for (CTEntry ctEntry :
					_ctEntryLocalService.getCTCollectionCTEntries(
						ctCollectionId)) {

				long classNameId = ctEntry.getModelClassNameId();

				AssetRendererFactory<?> assetRendererFactory =
					AssetRendererFactoryRegistryUtil.
						getAssetRendererFactoryByClassNameId(classNameId);

				if (assetRendererFactory == null) {
					continue;
				}

				if (classNameId == layoutClassNameId) {
					_addLayout(layoutIdsMap, ctEntry.getModelClassPK());
				}
				else {
					_addStagedModel(
						_portal.getClassName(classNameId),
						ctEntry.getModelClassPK(), user.getCompanyId(),
						stagedModelKeys, stagedModelsMap);
				}
			}

			if (layoutIdsMap.isEmpty() && stagedModelsMap.isEmpty()) {
				return 0;
			}

			_checkPermissions(layoutIdsMap, stagedModelsMap, userId);

			Map<String, String[]> layoutParameterMap = _buildParameterMap(
				LayoutAdminPortletKeys.LAYOUT_SET_LAYOUTS);

			int count = 0;

			for (Map.Entry<LayoutSetKey, Set<Long>> entry :
					layoutIdsMap.entrySet()) {

				LayoutSetKey layoutSetKey = entry.getKey();

				Map<String, Serializable> settingsMap =
					_exportImportConfigurationSettingsMapFactory.
						buildExportLayoutSettingsMap(
							user, layoutSetKey._groupId,
							layoutSetKey._privateLayout,
							ArrayUtil.toLongArray(entry.getValue()),
							layoutParameterMap);

				ExportImportConfiguration exportImportConfiguration =
					_exportImportConfigurationLocalService.
						addDraftExportImportConfiguration(
							userId, LayoutAdminPortletKeys.LAYOUT_SET_LAYOUTS,
							ExportImportConfigurationConstants.
								TYPE_EXPORT_LAYOUT,
							settingsMap);

				_exportImportService.exportLayoutsAsFileInBackground(
					exportImportConfiguration);

				count++;
			}

			Portlet portlet = _portletLocalService.getPortletById(
				ChangesetPortletKeys.CHANGESET);

			for (Map.Entry<Long, List<StagedModel>> entry :
					stagedModelsMap.entrySet()) {

				List<StagedModel> stagedModels = entry.getValue();

				Changeset changeset = Changeset.create(
				).addMultipleStagedModel(
					() -> stagedModels
				).build();

				_changesetManager.addChangeset(changeset);

				try {
					Map<String, String[]> changesetParameterMap =
						_buildParameterMap(ChangesetPortletKeys.CHANGESET);

					changesetParameterMap.put(
						"changesetUuid", new String[] {changeset.getUuid()});

					Map<String, Serializable> settingsMap =
						_exportImportConfigurationSettingsMapFactory.
							buildExportPortletSettingsMap(
								user, plid, entry.getKey(),
								ChangesetPortletKeys.CHANGESET,
								changesetParameterMap,
								_exportImportHelper.getPortletExportFileName(
									portlet));

					ExportImportConfiguration exportImportConfiguration =
						_exportImportConfigurationLocalService.
							addDraftExportImportConfiguration(
								userId,
								ExportImportConfigurationConstants.
									TYPE_EXPORT_PORTLET,
								settingsMap);

					_exportImportService.exportPortletInfoAsFileInBackground(
						exportImportConfiguration);
				}
				catch (Exception exception) {
					_changesetManager.removeChangeset(changeset.getUuid());

					throw exception;
				}

				count++;
			}

			return count;
		}
	}

	private void _addLayout(
		Map<LayoutSetKey, Set<Long>> layoutIdsMap, long plid) {

		Layout layout = _layoutLocalService.fetchLayout(plid);

		if ((layout != null) && layout.isDraftLayout()) {
			layout = _layoutLocalService.fetchLayout(layout.getClassPK());
		}

		if ((layout == null) || layout.isSystem()) {
			return;
		}

		Set<Long> layoutIds = layoutIdsMap.computeIfAbsent(
			new LayoutSetKey(layout.getGroupId(), layout.isPrivateLayout()),
			layoutSetKey -> new TreeSet<>());

		layoutIds.add(layout.getLayoutId());
	}

	private void _addStagedModel(
		String className, long classPK, long companyId,
		Set<String> stagedModelKeys,
		Map<Long, List<StagedModel>> stagedModelsMap) {

		StagedModelDataHandler<?> stagedModelDataHandler =
			StagedModelDataHandlerRegistryUtil.getStagedModelDataHandler(
				className);
		StagedModelRepository<?> stagedModelRepository =
			StagedModelRepositoryRegistryUtil.getStagedModelRepository(
				className);

		if ((stagedModelRepository == null) ||
			(stagedModelDataHandler == null) ||
			!stagedModelDataHandler.isEnabled(companyId)) {

			return;
		}

		StagedModel stagedModel = null;

		try {
			stagedModel = _getCurrentStagedModel(
				stagedModelRepository.getStagedModel(classPK));
		}
		catch (PortalException portalException) {
			if (_log.isDebugEnabled()) {
				_log.debug(portalException);
			}
		}

		if (!(stagedModel instanceof StagedGroupedModel)) {
			return;
		}

		StagedGroupedModel stagedGroupedModel = (StagedGroupedModel)stagedModel;

		if (stagedGroupedModel.getGroupId() == 0) {
			return;
		}

		if (stagedModel instanceof TrashedModel) {
			TrashedModel trashedModel = (TrashedModel)stagedModel;

			if (trashedModel.isInTrash()) {
				return;
			}
		}

		if (stagedModel instanceof WorkflowedModel) {
			WorkflowedModel workflowedModel = (WorkflowedModel)stagedModel;

			if (!ArrayUtil.contains(
					stagedModelDataHandler.getExportableStatuses(),
					workflowedModel.getStatus())) {

				return;
			}
		}

		if (!stagedModelKeys.add(
				className + StringPool.POUND +
					stagedModel.getPrimaryKeyObj())) {

			return;
		}

		List<StagedModel> stagedModels = stagedModelsMap.computeIfAbsent(
			stagedGroupedModel.getGroupId(), groupId -> new ArrayList<>());

		stagedModels.add(stagedModel);
	}

	private Map<String, String[]> _buildParameterMap(String portletId) {
		return _exportImportConfigurationParameterMapFactory.buildParameterMap(
			HashMapBuilder.put(
				ExportImportDateUtil.RANGE,
				new String[] {ExportImportDateUtil.RANGE_ALL}
			).put(
				PortletDataHandlerKeys.DELETIONS,
				new String[] {Boolean.FALSE.toString()}
			).put(
				PortletDataHandlerKeys.PERMISSIONS,
				new String[] {Boolean.TRUE.toString()}
			).put(
				PortletDataHandlerKeys.PORTLET_DATA,
				new String[] {Boolean.TRUE.toString()}
			).put(
				PortletDataHandlerKeys.PORTLET_DATA + StringPool.UNDERLINE +
					portletId,
				new String[] {Boolean.TRUE.toString()}
			).put(
				PortletDataHandlerKeys.PORTLET_DATA_ALL,
				new String[] {Boolean.FALSE.toString()}
			).build());
	}

	private void _checkPermission(
			String actionId, long groupId, PermissionChecker permissionChecker,
			long userId)
		throws PortalException {

		if (!GroupPermissionUtil.contains(
				permissionChecker, groupId, actionId)) {

			throw new PrincipalException.MustHavePermission(
				userId, Group.class.getName(), groupId, actionId);
		}
	}

	private void _checkPermissions(
			Map<LayoutSetKey, Set<Long>> layoutIdsMap,
			Map<Long, List<StagedModel>> stagedModelsMap, long userId)
		throws PortalException {

		PermissionChecker permissionChecker =
			PermissionThreadLocal.getPermissionChecker();

		for (LayoutSetKey layoutSetKey : layoutIdsMap.keySet()) {
			_checkPermission(
				ActionKeys.EXPORT_IMPORT_LAYOUTS, layoutSetKey._groupId,
				permissionChecker, userId);
		}

		for (long groupId : stagedModelsMap.keySet()) {
			_checkPermission(
				ActionKeys.EXPORT_IMPORT_PORTLET_INFO, groupId,
				permissionChecker, userId);
		}
	}

	private StagedModel _getCurrentStagedModel(StagedModel stagedModel)
		throws PortalException {

		if (stagedModel instanceof JournalArticle) {
			JournalArticle journalArticle = (JournalArticle)stagedModel;

			return _journalArticleLocalService.getArticle(
				journalArticle.getGroupId(), journalArticle.getArticleId());
		}

		if (stagedModel instanceof KBArticle) {
			KBArticle kbArticle = (KBArticle)stagedModel;

			KBArticle latestKBArticle =
				_kbArticleLocalService.fetchLatestKBArticle(
					kbArticle.getResourcePrimKey(),
					WorkflowConstants.STATUS_APPROVED);

			if (latestKBArticle != null) {
				return latestKBArticle;
			}

			return _kbArticleLocalService.fetchLatestKBArticle(
				kbArticle.getResourcePrimKey(), WorkflowConstants.STATUS_ANY);
		}

		if (stagedModel instanceof WikiPage) {
			WikiPage wikiPage = (WikiPage)stagedModel;

			return _wikiPageLocalService.fetchLatestPage(
				wikiPage.getResourcePrimKey(), WorkflowConstants.STATUS_ANY,
				true);
		}

		return stagedModel;
	}

	private static final Log _log = LogFactoryUtil.getLog(
		CTCollectionLARExporter.class);

	@Reference
	private ChangesetManager _changesetManager;

	@Reference
	private CTEntryLocalService _ctEntryLocalService;

	@Reference
	private ExportImportConfigurationLocalService
		_exportImportConfigurationLocalService;

	@Reference
	private ExportImportConfigurationParameterMapFactory
		_exportImportConfigurationParameterMapFactory;

	@Reference
	private ExportImportConfigurationSettingsMapFactory
		_exportImportConfigurationSettingsMapFactory;

	@Reference
	private ExportImportHelper _exportImportHelper;

	@Reference
	private ExportImportService _exportImportService;

	@Reference
	private JournalArticleLocalService _journalArticleLocalService;

	@Reference
	private KBArticleLocalService _kbArticleLocalService;

	@Reference
	private LayoutLocalService _layoutLocalService;

	@Reference
	private Portal _portal;

	@Reference
	private PortletLocalService _portletLocalService;

	@Reference
	private UserLocalService _userLocalService;

	@Reference
	private WikiPageLocalService _wikiPageLocalService;

	private static class LayoutSetKey implements Comparable<LayoutSetKey> {

		@Override
		public int compareTo(LayoutSetKey layoutSetKey) {
			int value = Long.compare(_groupId, layoutSetKey._groupId);

			if (value != 0) {
				return value;
			}

			return Boolean.compare(_privateLayout, layoutSetKey._privateLayout);
		}

		private LayoutSetKey(long groupId, boolean privateLayout) {
			_groupId = groupId;
			_privateLayout = privateLayout;
		}

		private final long _groupId;
		private final boolean _privateLayout;

	}

}