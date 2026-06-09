package com.fedex.be.dom;

import java.util.Calendar;
import java.util.Iterator;

import com.tibco.be.functions.property.PropertyArrayHelper;
import com.tibco.be.functions.property.PropertyHelper;
import com.tibco.cep.kernel.service.logging.Level;
import com.tibco.cep.kernel.service.logging.LogManagerFactory;
import com.tibco.cep.kernel.service.logging.Logger;
import com.tibco.cep.runtime.model.TypeManager;
import com.tibco.cep.runtime.model.element.Concept;
import com.tibco.cep.runtime.model.element.ContainedConcept;
import com.tibco.cep.runtime.model.element.Property;
import com.tibco.cep.runtime.model.element.PropertyArrayBoolean;
import com.tibco.cep.runtime.model.element.PropertyArrayConceptReference;
import com.tibco.cep.runtime.model.element.PropertyArrayContainedConcept;
import com.tibco.cep.runtime.model.element.PropertyArrayDateTime;
import com.tibco.cep.runtime.model.element.PropertyArrayDouble;
import com.tibco.cep.runtime.model.element.PropertyArrayInt;
import com.tibco.cep.runtime.model.element.PropertyArrayLong;
import com.tibco.cep.runtime.model.element.PropertyArrayString;
import com.tibco.cep.runtime.model.element.PropertyAtomBoolean;
import com.tibco.cep.runtime.model.element.PropertyAtomConceptReference;
import com.tibco.cep.runtime.model.element.PropertyAtomContainedConcept;
import com.tibco.cep.runtime.model.element.PropertyAtomDateTime;
import com.tibco.cep.runtime.model.element.PropertyAtomDouble;
import com.tibco.cep.runtime.model.element.PropertyAtomInt;
import com.tibco.cep.runtime.model.element.PropertyAtomLong;
import com.tibco.cep.runtime.model.element.PropertyAtomString;
import com.tibco.cep.runtime.model.event.EventPayload;
import com.tibco.cep.runtime.model.event.SimpleEvent;
import com.tibco.cep.runtime.model.event.impl.XiNodePayload;
import com.tibco.cep.runtime.session.RuleSession;
import com.tibco.xml.datamodel.XiNode;

public class EventHandler {
    private static final Logger LOGGER = LogManagerFactory.getLogManager().getLogger(ConceptSerializer.class);
	private RuleSession session = null;

	public EventHandler(RuleSession session) {
		this.session = session;
	}
	
    public Concept createConceptFromEvent(String uri, SimpleEvent event) {
    	Concept cons = createConcept(uri);
    	XiNode xiNode = null;
    	EventPayload payload = event.getPayload();
    	if (payload != null && payload instanceof com.tibco.cep.runtime.model.event.impl.XiNodePayload) {
    		xiNode = ((XiNodePayload) payload).getNode();
    		mapConceptProperties(cons, xiNode);
    	}
    	else {
            LOGGER.log(Level.INFO, "Ignore invalid payload class: %s", null == payload ? null : payload.getClass().getName());
    	}
    	return cons;
    }
    
    private void mapConceptProperties(Concept cons, XiNode node) {
    	@SuppressWarnings("unchecked")
		Iterator<XiNode> iter = node.getChildren();
    	while (iter.hasNext()) {
    		XiNode childNode = iter.next();
    		if (null == childNode.getName()) {
                LOGGER.log(Level.DEBUG, "Null child name for XiNode: %s", node.getName().getLocalName());
    			continue;
    		}
            String localName = childNode.getName().getLocalName();
            Property prop = getConceptProperty(cons, localName);
    		if (null == prop) {
				LOGGER.log(Level.DEBUG, "Ignore element %s. Property not defined in concept type %s.", localName, cons.getType());
    		}
    		else if (prop instanceof Property.PropertyConcept) {
				// create concept for the property
				Concept child = createConcept(getPropertyConceptType(prop));
				if (child != null) {
					// add child to cons
					if (prop instanceof PropertyAtomContainedConcept) {
						PropertyHelper.setContainedConcept((PropertyAtomContainedConcept) prop, (ContainedConcept) child, 0);
					} else if (prop instanceof PropertyAtomConceptReference) {
						PropertyHelper.setConceptReference((PropertyAtomConceptReference) prop, child, 0);
					} else if (prop instanceof PropertyArrayContainedConcept) {
						PropertyArrayHelper.appendContainedConcept((PropertyArrayContainedConcept) prop, (ContainedConcept) child, 0);
					} else if (prop instanceof PropertyArrayConceptReference) {
						PropertyArrayHelper.appendConceptReference((PropertyArrayConceptReference) prop, child, 0);
					}
					mapConceptProperties(child, childNode);
				}
    		}
    		else {
    			// set primitive properties of cons
    			setConceptProperty(prop, childNode.getStringValue());
    		}
    	}
    }
    
    /**
     * set primitive value of a concept property
     * @param prop concept property to be set
     * @param value 
     */
    private void setConceptProperty(Property prop, String value) {
		if (null == prop) {
			return;
		}
		if (prop instanceof Property.PropertyLong) {
			long v = 0;
			try {
				v = Long.parseLong(value);
			} catch (Exception e) {
				LOGGER.log(Level.WARN, "Cannot parse property %s long value: [%s]", prop.getName(), value);					
			}
			if (prop instanceof PropertyArrayLong) {
				PropertyArrayHelper.appendLong((PropertyArrayLong) prop, v, 0);
			} else {
				PropertyHelper.setLong((PropertyAtomLong) prop, v, 0);
			}
		} else if (prop instanceof Property.PropertyInt) {
			int v = 0;
			try {
				v = Integer.parseInt(value);
			} catch (Exception e) {
				LOGGER.log(Level.WARN, "Cannot parse property %s int value: [%s]", prop.getName(), value);					
			}
			if (prop instanceof PropertyArrayInt) {
				PropertyArrayHelper.appendInt((PropertyArrayInt) prop, v, 0);
			} else {
				PropertyHelper.setInt((PropertyAtomInt) prop, v, 0);
			}
		} else if (prop instanceof Property.PropertyDouble) {
			double v = 0;
			try {
				v = Double.parseDouble(value);
			} catch (Exception e) {
				LOGGER.log(Level.WARN, "Cannot parse property %s double value: [%s]", prop.getName(), value);					
			}
			if (prop instanceof PropertyArrayDouble) {
				PropertyArrayHelper.appendDouble((PropertyArrayDouble) prop, v, 0);
			} else {
				PropertyHelper.setDouble((PropertyAtomDouble) prop, v, 0);
			}
		} else if (prop instanceof Property.PropertyBoolean) {
			Boolean v = false;
			if (!value.isEmpty()) {
				v = value.matches("[tTyY].*");
			}
			if (prop instanceof PropertyArrayBoolean) {
				PropertyArrayHelper.appendBoolean((PropertyArrayBoolean) prop, v, 0);
			} else {
				PropertyHelper.setBoolean((PropertyAtomBoolean) prop, v, 0);
			}
		} else if (prop instanceof Property.PropertyString) {
			if (prop instanceof PropertyArrayString) {
				PropertyArrayHelper.appendString((PropertyArrayString) prop, value, 0);
			} else {
				PropertyHelper.setString((PropertyAtomString) prop, value, 0);
			}
		} else if (prop instanceof Property.PropertyDateTime) {
			try {
				Calendar v = javax.xml.bind.DatatypeConverter.parseDateTime(value);
				if (prop instanceof PropertyArrayDateTime) {
					PropertyArrayHelper.appendDateTime((PropertyArrayDateTime) prop, v, 0);
				} else {
					PropertyHelper.setDateTime((PropertyAtomDateTime) prop, v, 0);
				}
			} catch (Exception e) {
				LOGGER.log(Level.WARN, "Cannot parse property %s datetime value: [%s]", prop.getName(), value);					
			}
		}    	
    }

	private Concept createConcept(String uri) {
		try {
			TypeManager mgr = session.getRuleServiceProvider().getTypeManager();
			return (Concept) mgr.createEntity(uri);
		} catch (Exception e) {
			LOGGER.log(Level.WARN, "Exception creating concept of type %s: %s", uri, e.getMessage());					
			e.printStackTrace();
			return null;
		}
	}

	private Property getConceptProperty(Concept cons, String propertyName) {
		if (null == cons) {
			return null;
		}
		String prop = propertyName;
		if ("id".equals(prop)) {
			prop = "idField";
		}
		return cons.getProperty(prop);
	}

	private String getPropertyConceptType(Property prop) {
		if (prop instanceof Property.PropertyConcept) {
			Property.PropertyConcept pc = (Property.PropertyConcept) prop;
			String type = pc.getType().getName();
			if (type != null && type.startsWith("be.gen.")) {
				type = type.substring(6);
				return type.replace('.', '/');
			}
		}
		return null;
	}
}
