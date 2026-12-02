/**
 * SPDX-FileCopyrightText: (c) 2000 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

import {expect, mergeTests} from '@playwright/test';

import {apiHelpersTest} from '../../../fixtures/apiHelpersTest';
import {changeTrackingPagesTest} from '../../../fixtures/changeTrackingPagesTest';
import {isolatedSiteTest} from '../../../fixtures/isolatedSiteTest';
import getBasicWebContentStructureId from '../../../utils/structured-content/getBasicWebContentStructureId';
import {waitForAlert} from '../../../utils/waitForAlert';

export const test = mergeTests(
	apiHelpersTest,
	changeTrackingPagesTest,
	isolatedSiteTest
);

test('LPD-89485 Export row action starts the export after the confirmation', async ({
	apiHelpers,
	changeTrackingPage,
	ctCollection,
	page,
	site,
}) => {
	await changeTrackingPage.workOnPublication(ctCollection);

	await apiHelpers.jsonWebServicesJournal.addWebContent({
		ddmStructureId: await getBasicWebContentStructureId(apiHelpers),
		groupId: site.id,
	});

	await apiHelpers.headlessChangeTracking.publishCTCollection(
		ctCollection.body.id
	);

	await page.reload();

	await changeTrackingPage.goToPublicationHistory();

	const collectionRowItem = page
		.locator('.fds tr')
		.filter({hasText: ctCollection.body.name})
		.first();

	await expect(collectionRowItem).toBeVisible();

	await collectionRowItem.getByRole('button', {name: 'Actions'}).click();

	const exportMenuItem = page.getByRole('menuitem', {name: 'Export'});

	await expect(exportMenuItem).toBeVisible();

	let dialogMessage = '';

	page.on('dialog', async (dialog) => {
		dialogMessage = dialog.message();

		await dialog.accept();
	});

	await exportMenuItem.click();

	await waitForAlert(page, 'Success:Your request completed successfully.');

	expect(dialogMessage).toBe(
		'This will export the current version of the content this publication changed. Each site produces one or more export files, and you will be notified when each export finishes.'
	);
});

test('LPD-89485 Export row action shows an alert when the publication has no changes to export', async ({
	apiHelpers,
	changeTrackingPage,
	ctCollection,
	page,
	site,
}) => {
	await changeTrackingPage.workOnPublication(ctCollection);

	const company =
		await apiHelpers.jsonWebServicesCompany.getCompanyByWebId(
			'liferay.com'
		);

	const role = await apiHelpers.headlessAdminUser.getRoleByName('User');

	await apiHelpers.jsonWebServicesResourcePermissionApiHelper.setIndividualResourcePermissions(
		['VIEW'],
		company.companyId,
		'0',
		'com.liferay.portal.kernel.model.Group',
		site.id,
		String(role.id)
	);

	await apiHelpers.headlessChangeTracking.publishCTCollection(
		ctCollection.body.id
	);

	await page.reload();

	await changeTrackingPage.goToPublicationHistory();

	const collectionRowItem = page
		.locator('.fds tr')
		.filter({hasText: ctCollection.body.name})
		.first();

	await expect(collectionRowItem).toBeVisible();

	await collectionRowItem.getByRole('button', {name: 'Actions'}).click();

	page.on('dialog', (dialog) => dialog.accept());

	await page.getByRole('menuitem', {name: 'Export'}).click();

	await waitForAlert(
		page,
		'Error:This publication does not contain any changes to export.',
		{type: 'danger'}
	);

	await expect(
		page.getByText('Your request completed successfully.')
	).toBeHidden();
});
