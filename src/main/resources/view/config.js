import { GraphicEntityModule } from './entity-module/GraphicEntityModule.js';
import { TooltipModule } from './tooltip-module/TooltipModule.js';
import { EndScreenModule } from './endscreen-module/EndScreenModule.js';
import { ToggleModule } from './toggle-module/ToggleModule.js';

export const modules = [
	GraphicEntityModule,
	TooltipModule,
	EndScreenModule,
	ToggleModule
];

// Viewer options (gear icon): show or hide the radars
export const options = [
	ToggleModule.defineToggle({
		toggle: 'radar',
		title: 'RADAR',
		values: {
			'ON': true,
			'OFF': false
		},
		default: false
	})
];
