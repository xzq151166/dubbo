/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.dubbo.rpc.cluster.filter;

import org.apache.dubbo.common.URL;
import org.apache.dubbo.common.constants.CommonConstants;
import org.apache.dubbo.common.extension.Activate;
import org.apache.dubbo.common.utils.UrlUtils;
import org.apache.dubbo.rpc.Exporter;
import org.apache.dubbo.rpc.Invoker;
import org.apache.dubbo.rpc.Protocol;
import org.apache.dubbo.rpc.ProtocolServer;
import org.apache.dubbo.rpc.RpcException;
import org.apache.dubbo.rpc.model.ScopeModelUtil;

import java.util.List;

import static org.apache.dubbo.common.constants.CommonConstants.REFERENCE_FILTER_KEY;
import static org.apache.dubbo.common.constants.CommonConstants.SERVICE_FILTER_KEY;

/**
 * ListenerProtocol
 */
@Activate(order = 100)
public class ProtocolFilterWrapper implements Protocol {

    private final Protocol protocol;
    //todo ======dubbo调用栈=======博客：https://segmentfault.com/a/1190000043234351?sort=newest，其实dubbo在层级设计上相当考究，尤其是对Potocol这个interface的设计，很需要深入去理解，只有彻底理解了这个接口，才有可能真正读懂Dubbo，首先，Protocol是最核心的接口，定义了invoker最重要的export和refer两个方法，export可以理解为对invoker的生成和层层代理加强的过程，最后会生成一个exporter用于当做dubbo调用逻辑的载体，refer则可以认为是消费者对生产者提供的服务的一种绑定，包括对连接的建立和维护的过程。potocol的接口实现众多，而且有一些默认的规则，比如wapper命名之类的，默认的potocol构造方法的注入等等，很考究，然后是注册regitstryPotocol这个类，最终才是DubboPotocol，DubboPotocol的reply方法，定义了如何响应dubbo请求，export方法定义了exporter的存放和管理，refer方法定义了如何建立和维护连接，紧接着，在refer方法中会深入到dubbo对netty的封装，也就是进入了所谓的exchange层，再就是transport层等等。总结一下，我觉得dubbo最牛的地方在于其性能细节+扩展性，性能比较细节的地方，一个是invoker的封装使用Javassist而不是jdk，是轻量化的动态代理实现，避免反射对性能的影响，然后就是无与伦比的扩展性，深度优化了spi方案，提供了非常优秀的扩展性实现，几乎所有层级都可以支持动态实现。 值得注意的是，dubbo的invoker模型的理解也很关键，这个是双向统一性的，也就是说，invoker既是提供者提供服务的入口，也是消费者消费服务的入口，双向统一的协议，而exporter则只是在提供者端存在，用于管理invoker生命周期的
    public ProtocolFilterWrapper(Protocol protocol) {
        if (protocol == null) {
            throw new IllegalArgumentException("protocol == null");
        }
        this.protocol = protocol;
    }
    @Override
    public int getDefaultPort() {
        return protocol.getDefaultPort();
    }
    @Override
    public <T> Exporter<T> export(Invoker<T> invoker) throws RpcException {
        if (UrlUtils.isRegistry(invoker.getUrl())) {//todo [Dubbo调用栈详解]核心区分协议类型的逻辑
            return protocol.export(invoker);
        }
        FilterChainBuilder builder = getFilterChainBuilder(invoker.getUrl());
        return protocol.export(builder.buildInvokerChain(invoker, SERVICE_FILTER_KEY, CommonConstants.PROVIDER));//todo export构建producer filter链
    }

    private <T> FilterChainBuilder getFilterChainBuilder(URL url) {
        return ScopeModelUtil.getExtensionLoader(FilterChainBuilder.class, url.getScopeModel()).getDefaultExtension();
    }

    @Override
    public <T> Invoker<T> refer(Class<T> type, URL url) throws RpcException {
        if (UrlUtils.isRegistry(url)) {
            return protocol.refer(type, url);
        }
        FilterChainBuilder builder = getFilterChainBuilder(url);//todo refer构建consumer的filter链
        return builder.buildInvokerChain(protocol.refer(type, url), REFERENCE_FILTER_KEY, CommonConstants.CONSUMER);
    }

    @Override
    public void destroy() {
        protocol.destroy();
    }

    @Override
    public List<ProtocolServer> getServers() {
        return protocol.getServers();
    }

}
