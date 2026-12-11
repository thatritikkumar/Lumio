package com.example.widget

import com.example.model.WidgetSize

class LumioSmallAppWidgetProvider : LumioAppWidgetProvider(defaultProviderSize = WidgetSize.SIZE_2X2)

class LumioLargeAppWidgetProvider : LumioAppWidgetProvider(defaultProviderSize = WidgetSize.SIZE_4X4)
