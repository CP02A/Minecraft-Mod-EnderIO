package com.enderio.enderio.api.filter;

import com.enderio.core.common.transfer.IItemHandler;

public record ItemFilterContext(IItemHandler target, ItemFilterDirection direction) {}
