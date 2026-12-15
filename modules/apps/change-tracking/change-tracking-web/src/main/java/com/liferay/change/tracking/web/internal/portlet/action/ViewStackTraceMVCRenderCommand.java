/**
 * SPDX-FileCopyrightText: (c) 2024 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.change.tracking.web.internal.portlet.action;

import com.liferay.change.tracking.constants.CTPortletKeys;
import com.liferay.change.tracking.exception.NoSuchProcessException;
import com.liferay.change.tracking.model.CTProcess;
import com.liferay.change.tracking.service.CTProcessLocalService;
import com.liferay.portal.background.task.model.BackgroundTask;
import com.liferay.portal.background.task.service.BackgroundTaskLocalService;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.portlet.bridges.mvc.MVCRenderCommand;
import com.liferay.portal.kernel.security.permission.ActionKeys;
import com.liferay.portal.kernel.security.permission.PermissionThreadLocal;
import com.liferay.portal.kernel.security.permission.resource.ModelResourcePermission;
import com.liferay.portal.kernel.util.MapUtil;
import com.liferay.portal.kernel.util.ParamUtil;

import jakarta.portlet.PortletException;
import jakarta.portlet.RenderRequest;
import jakarta.portlet.RenderResponse;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * @author Gislayne Vitorino
 */
@Component(
	property = {
		"jakarta.portlet.name=" + CTPortletKeys.PUBLICATIONS,
		"mvc.command.name=/change_tracking/view_stack_trace"
	},
	service = MVCRenderCommand.class
)
public class ViewStackTraceMVCRenderCommand implements MVCRenderCommand {

	@Override
	public String render(
			RenderRequest renderRequest, RenderResponse renderResponse)
		throws PortletException {

		try {
			long backgroundTaskId = ParamUtil.getLong(
				renderRequest, "backgroundTaskId");

			BackgroundTask backgroundTask =
				_backgroundTaskLocalService.getBackgroundTask(backgroundTaskId);

			long ctCollectionId = MapUtil.getLong(
				backgroundTask.getTaskContextMap(), "ctCollectionId");

			for (CTProcess ctProcess :
					_ctProcessLocalService.getCTProcesses(ctCollectionId)) {

				if (ctProcess.getBackgroundTaskId() == backgroundTaskId) {
					_ctProcessModelResourcePermission.check(
						PermissionThreadLocal.getPermissionChecker(), ctProcess,
						ActionKeys.VIEW);

					return "/publications/view_stack_trace.jsp";
				}
			}

			throw new NoSuchProcessException(
				"No publication process exists for background task " +
					backgroundTaskId);
		}
		catch (PortalException portalException) {
			throw new PortletException(portalException);
		}
	}

	@Reference
	private BackgroundTaskLocalService _backgroundTaskLocalService;

	@Reference
	private CTProcessLocalService _ctProcessLocalService;

	@Reference(
		target = "(model.class.name=com.liferay.change.tracking.model.CTProcess)"
	)
	private ModelResourcePermission<CTProcess>
		_ctProcessModelResourcePermission;

}