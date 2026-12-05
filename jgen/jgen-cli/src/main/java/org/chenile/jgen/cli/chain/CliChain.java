package org.chenile.jgen.cli.chain;

import org.chenile.jgen.cli.CliContext;
import org.chenile.owiz.impl.Chain;

/** Supports the existing graceful exits for an empty registry or a missing blueprint input. */
public class CliChain extends Chain<CliContext> {
    @Override
    protected boolean shouldStopChain(CliContext context) {
        return context.stopped;
    }
}
